/*
 * Copyright 2026 The University of Manchester, UK
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package no.s11.wpsld.cli;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import no.s11.wpsld.masp.ProfileCache;
import picocli.CommandLine;

/** wpsld-cli's commands on crates made for each test, with the bundled profiles only and offline */
public class TestCli {
	/** A crate with problems: no licence, a type and an ORCID iD written otherwise, an object without @id */
	private static final String BROKEN = String.join("\r\n",
			"{\"@context\": \"https://w3id.org/ro/crate/1.2/context\", \"@graph\": [",
			" {\"@id\": \"ro-crate-metadata.json\", \"@type\": \"CreativeWork\", \"about\": {\"@id\": \"./\"},",
			"  \"conformsTo\": {\"@id\": \"https://w3id.org/ro/crate/1.2\"}},",
			" {\"@id\": \"./\", \"@type\": \"Dataset\", \"name\": \"Broken\", \"description\": \"On purpose\",",
			"  \"datePublished\": \"2026-11-16\",",
			"  \"conformsTo\": [{\"@id\": \"https://language-research-technology.github.io/ro-crate-masp/profiles/ro-crate/profile-crate\"},",
			"   {\"@id\": \"https://example.org/no-such-profile\"}],",
			"  \"author\": {\"@id\": \"http://orcid.org/0000-0002-1825-0097\"},",
			"  \"citation\": \"{\\\"@id\\\": \\\"https://doi.org/10.5281/zenodo.1234\\\"}\",",
			"  \"funder\": {\"@type\": \"Organization\", \"name\": \"A funder\"}},",
			" {\"@id\": \"http://orcid.org/0000-0002-1825-0097\", \"@type\": \"http://schema.org/Person\", \"name\": \"Josiah Carberry\"}",
			"]}", "");

	private Path folder;
	private Path metadata;
	private final StringWriter out = new StringWriter();
	private final StringWriter err = new StringWriter();

	@Before
	public void crate() throws Exception {
		folder = Files.createTempDirectory("wpsld-cli");
		metadata = Files.writeString(folder.resolve("ro-crate-metadata.json"), BROKEN);
	}

	private int run(String... args) {
		CommandLine line = Main.commandLine(new Main(ProfileCache::bundled));
		line.setOut(new PrintWriter(out));
		line.setErr(new PrintWriter(err));
		return line.execute(args);
	}

	/** Files in the folder that the crate doesn't describe: warnings, which don't fail the check */
	@Test
	public void filesNotInTheCrateWarned() throws Exception {
		assertEquals(0, run("repair", folder.toString()));
		Files.writeString(metadata, Files.readString(metadata).replace("\"datePublished\"",
				"\"license\": {\"@id\": \"http://spdx.org/licenses/CC0-1.0\"}, \"datePublished\""));
		out.getBuffer().setLength(0);
		assertEquals(0, run("check", "--offline", folder.toString()));
		assertFalse(out.toString(), out.toString().contains("Warning:"));
		Files.writeString(folder.resolve("notes.txt"), "Not in the crate");
		out.getBuffer().setLength(0);
		assertEquals(0, run("check", "--offline", folder.toString()));
		assertTrue(out.toString(), out.toString().contains("Warning: notes.txt is in the crate's folder, but not in the crate"));
		assertTrue(out.toString().contains("Passed. 1 warning."));
	}

	@Test
	public void checkFindsProblemsByProfile() throws Exception {
		assertEquals(1, run("check", "--offline", folder.toString()));
		String text = out.toString();
		// The bundled profile, though written without its trailing slash
		assertTrue(text, text.contains("Profiles: RO-Crate Machine Actionable Profile"));
		assertTrue(text, text.contains("Profile not found: https://example.org/no-such-profile"));
		assertTrue(text, text.contains("• The root data entity must have a license"));
		assertTrue(text, text.contains("Warning: ./ funder has an object written in it without an @id"));

		out.getBuffer().setLength(0);
		assertEquals(1, run("check", "--offline", "--json", metadata.toString()));
		// As rocrate-validator's JSON
		JsonNode report = new ObjectMapper().readTree(out.toString());
		assertEquals("wpsld-cli", report.at("/meta/generated_by").asText());
		assertFalse(report.get("passed").asBoolean());
		assertEquals("https://language-research-technology.github.io/ro-crate-masp/profiles/ro-crate/profile-crate/",
				report.at("/validation_settings/profile_identifiers/0").asText());
		assertTrue(report.get("unknown_profiles").has("https://example.org/no-such-profile"));
		JsonNode license = null;
		for (JsonNode issue : report.get("issues")) {
			if (issue.at("/check/identifier").asText().equals("rocrate:root-license")) {
				license = issue;
			}
		}
		assertNotNull(report.toString(), license);
		assertEquals("REQUIRED", license.get("severity").asText());
		assertEquals("./", license.get("violatingEntity").asText());
		assertEquals("http://schema.org/license", license.get("violatingProperty").asText());
		assertTrue(license.get("violatingPropertyValue").isNull());
		assertEquals("https://w3id.org/ro/crate/1.3", license.at("/check/requirement/profile/uri").asText());
		// Each issue once, though the profile requires a license too
		assertEquals(1, report.get("issues").findValues("message").stream()
				.filter(m -> m.asText().equals("The root data entity must have a license")).count());
		// Warnings don't fail
		JsonNode funder = report.get("issues").get(0);
		assertEquals("RECOMMENDED", funder.get("severity").asText());
		assertTrue(funder.get("message").asText().startsWith("./ funder has an object"));
	}

	@Test
	public void repairInPlaceKeepingLineEnds() throws Exception {
		assertEquals(0, run("repair", "--dry-run", folder.toString()));
		assertTrue(out.toString().contains("ORCID iDs:\n• http://orcid.org/0000-0002-1825-0097 is now"));
		assertTrue(out.toString().contains("References written as text, now references:\n"
				+ "• ./: citation https://doi.org/10.5281/zenodo.1234"));
		assertTrue(out.toString().contains("Not written (--dry-run)."));
		assertEquals(BROKEN, Files.readString(metadata));

		assertEquals(0, run("repair", folder.toString()));
		String repaired = Files.readString(metadata);
		assertTrue(repaired.contains("\"https://orcid.org/0000-0002-1825-0097\""));
		assertTrue(repaired.contains("\"#organization-1\""));
		assertFalse(repaired.contains("http://schema.org/Person"));
		// Every line ends as in the file read
		assertFalse(repaired.replace("\r\n", "").contains("\n"));

		out.getBuffer().setLength(0);
		assertEquals(0, run("repair", folder.toString()));
		assertEquals("Nothing to repair.", out.toString().strip());
	}

	@Test
	public void previewBesideOrWhereGiven() throws Exception {
		Path preview = folder.resolve("ro-crate-preview.html");
		Files.writeString(preview, "<html><meta name=\"generator\" content=\"rochtml\"></html>");
		assertEquals(1, run("preview", "--offline", folder.toString()));
		assertTrue(err.toString().contains("is another tool's preview"));

		assertEquals(0, run("preview", "--offline", "--replace-other", "--describe", folder.toString()));
		assertTrue(Files.readString(preview).contains("<title>Broken</title>"));
		// The profile's labels
		assertTrue(Files.readString(preview).contains("<th>Conforms to</th>"));
		assertTrue(Files.list(folder.resolve("ro-crate-preview_files")).findFirst().orElseThrow().getFileName()
				.toString().startsWith("old-ro-crate-preview-"));
		JsonNode graph = new ObjectMapper().readTree(metadata.toFile()).get("@graph");
		assertEquals(1, graph.findValues("@id").stream().filter(id -> id.asText().equals("ro-crate-preview.html"))
				.count());

		// A detached crate's needs a file to go in
		Path detached = Files.writeString(folder.resolve("other-ro-crate-metadata.json"), BROKEN);
		assertEquals(2, run("preview", "--offline", detached.toString()));
		Path elsewhere = folder.resolve("elsewhere.html");
		assertEquals(0, run("preview", "--offline", "-o", elsewhere.toString(), detached.toString()));
		assertTrue(Files.readString(elsewhere).contains("<title>Broken</title>"));
	}

	/** An attached crate with a file in its folder and one that is not, published at https://example.org/birds/ */
	private static final String ATTACHED = String.join("\n",
			"{\"@context\": \"https://w3id.org/ro/crate/1.2/context\", \"@graph\": [",
			" {\"@id\": \"ro-crate-metadata.json\", \"@type\": \"CreativeWork\", \"about\": {\"@id\": \"./\"},",
			"  \"conformsTo\": {\"@id\": \"https://w3id.org/ro/crate/1.2\"}},",
			" {\"@id\": \"./\", \"@type\": \"Dataset\", \"name\": \"Bird survey\",",
			"  \"identifier\": \"https://example.org/birds/\",",
			"  \"hasPart\": [{\"@id\": \"data/birds.csv\"}, {\"@id\": \"notes.txt\"}]},",
			" {\"@id\": \"data/birds.csv\", \"@type\": \"File\"},",
			" {\"@id\": \"notes.txt\", \"@type\": \"File\"}",
			"]}", "");

	private String ids(Path file) throws Exception {
		return new ObjectMapper().readTree(file.toFile()).get("@graph").findValues("@id").toString();
	}

	/** Detached as Crate > Detach… does, beside the attached crate, which is left as it was */
	@Test
	public void detach() throws Exception {
		Files.writeString(metadata, ATTACHED);
		Files.createDirectories(folder.resolve("data"));
		Files.writeString(folder.resolve("data/birds.csv"), "bird,count");
		assertEquals(0, run("detach", folder.toString()));
		Path detached = folder.resolve("bird-survey-ro-crate-metadata.json");
		assertTrue(out.toString(), out.toString().contains("Base: https://example.org/birds/"));
		assertTrue(out.toString().contains("• data/birds.csv → https://example.org/birds/data/birds.csv"));
		assertEquals(ATTACHED, Files.readString(metadata));
		String written = ids(detached);
		assertTrue(written, written.contains("\"https://example.org/birds/\""));
		assertTrue(written.contains("\"https://example.org/birds/notes.txt\""));
		assertFalse(written.contains("\"./\""));

		// Not written over, nor as an attached crate's file
		byte[] before = Files.readAllBytes(detached);
		assertEquals(1, run("detach", folder.toString()));
		assertTrue(err.toString(), err.toString().contains("exists: not written over"));
		assertEquals(1, run("detach", "-o", folder.resolve("ro-crate-metadata.json").toString(), folder.toString()));
		assertEquals(1, run("detach", "--base", "file:///tmp/birds", "-o", folder.resolve("x.json").toString(),
				folder.toString()));
		assertTrue(err.toString(), err.toString().contains("only means something on this computer"));
		assertFalse(Files.exists(folder.resolve("x.json")));
		assertEquals(2, run("detach", "--base", "data/", "-o", folder.resolve("x.json").toString(), folder.toString()));
		assertArrayEquals(before, Files.readAllBytes(detached));
		assertEquals(ATTACHED, Files.readString(metadata));

		// An anonymous base, kept as @base
		Path anonymous = folder.resolve("anonymous.json");
		assertEquals(0, run("detach", "--anonymous", "-o", anonymous.toString(), folder.toString()));
		JsonNode json = new ObjectMapper().readTree(anonymous.toFile());
		assertTrue(json.toString(), json.get("@context").toString().contains("\"@base\":\"arcp://uuid,"));
		assertTrue(ids(anonymous).contains("notes.txt\""));
		assertTrue(ids(anonymous).contains("\"./\""));

		// Without anything to say where it is published
		Files.writeString(metadata, ATTACHED.replace("  \"identifier\": \"https://example.org/birds/\",\n", ""));
		assertEquals(2, run("detach", "-o", folder.resolve("y.json").toString(), folder.toString()));
		assertTrue(err.toString(), err.toString().contains("give a --base"));
		assertFalse(Files.exists(folder.resolve("y.json")));
	}

	/** Detached and attached again: the @ids as they were */
	@Test
	public void attachReversesDetach() throws Exception {
		Files.writeString(metadata, ATTACHED);
		Files.createDirectories(folder.resolve("data"));
		Files.writeString(folder.resolve("data/birds.csv"), "bird,count");
		String attachedIds = ids(metadata);
		Path elsewhere = Files.createTempDirectory("wpsld-cli-detached");
		Path detached = elsewhere.resolve("birds.json");
		assertEquals(0, run("detach", "--record-base", "-o", detached.toString(), folder.toString()));

		// Not to a folder that has none of its files, nor over another crate
		assertEquals(1, run("attach", detached.toString()));
		assertTrue(err.toString(), err.toString().contains("None of the crate's 2 files are in"));
		assertFalse(Files.exists(elsewhere.resolve("ro-crate-metadata.json")));
		assertEquals(1, run("attach", detached.toString(), folder.toString()));
		assertTrue(err.toString(), err.toString().contains("has a crate's ro-crate-metadata.json already"));
		assertEquals(2, run("attach", detached.toString(), folder.resolve("missing").toString()));

		Path other = Files.createDirectories(Files.createTempDirectory("wpsld-cli-attached").resolve("data"))
				.getParent();
		Files.writeString(other.resolve("data/birds.csv"), "bird,count");
		assertEquals(0, run("attach", detached.toString(), other.toString()));
		assertTrue(out.toString(), out.toString().contains("1 of the crate's 2 files are in " + other.toAbsolutePath().normalize()
				+ "; e.g. notes.txt is not."));
		Path attached = other.resolve("ro-crate-metadata.json");
		assertEquals(attachedIds, ids(attached));
		assertFalse(Files.readString(attached).contains("@base"));
		// Attached already
		out.getBuffer().setLength(0);
		assertEquals(0, run("attach", other.toString()));
		assertTrue(out.toString(), out.toString().contains("Attached already: nothing written."));

		// Anywhere, if insisted
		assertEquals(0, run("attach", "--force", "--keep-absolute", detached.toString()));
		assertTrue(ids(elsewhere.resolve("ro-crate-metadata.json")).contains("https://example.org/birds/notes.txt"));
	}

	/** The attached crate served at /birds/ro-crate-metadata.json on a local server; stopped after each test */
	private URI serveBirds() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			if (exchange.getRequestURI().getPath().equals("/birds/ro-crate-metadata.json")) {
				byte[] body = ATTACHED.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "application/ld+json");
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
			} else {
				exchange.sendResponseHeaders(404, -1);
			}
			exchange.close();
		});
		server.start();
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/birds/ro-crate-metadata.json");
	}

	private HttpServer server;

	@After
	public void stop() {
		if (server != null) {
			server.stop(0);
		}
	}

	/** A crate given as a URL: read as File > Open URL does; written only to a file or folder given */
	@Test
	public void fromUrl() throws Exception {
		String url = serveBirds().toString();
		String base = url.replace("ro-crate-metadata.json", "");
		assertEquals(1, run("check", "--offline", url));
		assertTrue(out.toString(), out.toString().startsWith(url));
		assertEquals(2, run("repair", url));
		assertTrue(err.toString(), err.toString().contains("give one with -o"));
		assertEquals(0, run("repair", "--dry-run", url));
		assertEquals(2, run("preview", "--offline", url));
		assertTrue(err.toString(), err.toString().contains("A crate from the web's preview has no folder here"));

		// Detached against where it is, not what it says (example.org)
		Path detached = folder.resolve("birds.json");
		assertEquals(0, run("detach", "-o", detached.toString(), url));
		assertTrue(out.toString(), out.toString().contains("Base: " + base + ", where it was retrieved from"));
		assertTrue(ids(detached), ids(detached).contains("\"" + base + "data/birds.csv\""));
		assertTrue(ids(detached).contains("\"" + base + "\""));

		// Attached to a folder given, which has to have its files
		assertEquals(2, run("attach", url));
		Path empty = Files.createTempDirectory("wpsld-cli-empty");
		assertEquals(1, run("attach", url, empty.toString()));
		assertTrue(err.toString(), err.toString().contains("download them there from " + base + " first"));
		assertFalse(Files.exists(empty.resolve("ro-crate-metadata.json")));
		Path other = Files.createDirectories(Files.createTempDirectory("wpsld-cli-attached").resolve("data"))
				.getParent();
		Files.writeString(other.resolve("data/birds.csv"), "bird,count");
		assertEquals(0, run("attach", url, other.toString()));
		Files.writeString(metadata, ATTACHED);
		assertEquals(ids(metadata), ids(other.resolve("ro-crate-metadata.json")));
	}

	/** In a Windows console's code page, not UTF-8; what it lacks in ASCII */
	@Test
	public void consoleEncoding() throws Exception {
		String text = "• Cédric: Person → Person…";
		for (String encoding : List.of("IBM850", "UTF-8")) {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			PrintWriter console = Main.console(new PrintStream(bytes, true, encoding));
			console.print(text);
			console.flush();
			assertEquals(encoding.equals("UTF-8") ? text : "* Cédric: Person -> Person...", bytes.toString(encoding));
		}
	}

	@Test
	public void unreadable() throws Exception {
		assertEquals(2, run("check", folder.resolve("missing").toString()));
		assertTrue(err.toString(), err.toString().startsWith("wpsld-cli: No such file or folder:"));
		Files.writeString(metadata, "not JSON");
		assertEquals(2, run("check", folder.toString()));
		assertTrue(out.toString().contains("Couldn't be read."));
		assertEquals(2, run("repair", folder.toString()));
		assertEquals(2, run());
	}
}
