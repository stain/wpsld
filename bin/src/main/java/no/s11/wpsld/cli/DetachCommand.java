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

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;

import no.s11.wpsld.crate.Crate;
import no.s11.wpsld.crate.Entity;
import no.s11.wpsld.crate.SafeSave;
import no.s11.wpsld.crate.WebCrate;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Spec;

/**
 * wpsld-cli detach: Crate &gt; Detach…, as the editor does it, and then
 * saving the crate detached, under the name RO-Crate suggests. What the
 * editor asks about first (a <code>file:</code> base, a file written over,
 * a detached crate saved as <code>ro-crate-metadata.json</code>) is refused
 * here unless --force, writing nothing.
 */
@Command(name = "detach", mixinStandardHelpOptions = true,
		description = { "Detach a crate as wpsld's Crate > Detach… does: make its relative @ids absolute against a"
				+ " base, as RO-Crate requires of a detached crate, which has no folder; with a web address as the"
				+ " base, the root data entity's ./ too. A crate from the web is detached against where it is"
				+ " there, by default.",
				"Written to the file given with -o; else a detached crate in place, an attached one beside its"
						+ " ro-crate-metadata.json, which is left as it is, and one from the web in the current folder,"
						+ " under the name RO-Crate suggests, e.g. bird-survey-ro-crate-metadata.json.",
				"Nothing is written if there is no base to use, or (unless --force) the base is a file: address,"
						+ " a file would be written over, or the file is named ro-crate-metadata.json." })
final class DetachCommand implements Callable<Integer> {
	@ParentCommand
	private Main main;
	@Spec
	private CommandSpec spec;

	@Parameters(paramLabel = "CRATE", description = "The crate's folder, its metadata file, or an https: URL"
			+ " that leads to it")
	private String crate;

	@Option(names = { "-b", "--base" }, paramLabel = "URI",
			description = "The https:, http: or arcp: address the relative @ids are made absolute against;"
					+ " by default, for a crate from the web, where its relative @ids lead there, else what the"
					+ " crate says its root is: its root's @id, identifier or cite-as, if a web address")
	private String base;

	@Option(names = "--anonymous", description = "Use a new anonymous base, arcp://uuid,…/, for a crate that is"
			+ " not published anywhere (and keep it as @base, as with --record-base)")
	private boolean anonymous;

	@Option(names = "--record-base", description = "Also keep the base as @base in the crate's @context")
	private boolean recordBase;

	@Option(names = "--use-download-addresses", description = "Make a file's own contentUrl (or url), where it has"
			+ " one, its @id")
	private boolean useDownloadAddresses;

	@Option(names = { "-o", "--output" }, paramLabel = "FILE", description = "Write the detached crate to this file")
	private Path output;

	@Option(names = "--force", description = "Use a file: base, write over an existing file, or write the detached"
			+ " crate as ro-crate-metadata.json")
	private boolean force;

	@Option(names = "--dry-run", description = "Only say what would be done; write nothing")
	private boolean dryRun;

	@Override
	public Integer call() throws IOException {
		PrintWriter out = spec.commandLine().getOut();
		PrintWriter err = spec.commandLine().getErr();
		try {
			OpenedCrate opened = OpenedCrate.open(crate, main::retriever);
			if (opened.document().crate().isEmpty()) {
				opened.document().problems().forEach(err::println);
				return Main.UNUSABLE;
			}
			Crate detached = opened.document().crate().get();
			List<Entity> relative = detached.relativeEntities();
			if (anonymous && base != null) {
				err.println("Either --base or --anonymous, not both");
				return Main.UNUSABLE;
			}
			Optional<URI> chosen;
			if (anonymous) {
				chosen = Optional.of(WebCrate.newAnonymousBase());
				recordBase = true;
			} else if (base != null) {
				chosen = WebCrate.folderBase(base);
				if (chosen.isEmpty()) {
					err.println(base + " is not an https:, http: or arcp: address");
					return Main.UNUSABLE;
				}
			} else {
				// As the Detach dialog fills it in
				Optional<WebCrate.Root> suggested = opened.web()
						.flatMap(w -> w.base().map(b -> new WebCrate.Root(b, "where it was retrieved from")))
						.or(() -> WebCrate.rootsOf(detached.getRoot()).stream().findFirst());
				chosen = suggested.flatMap(r -> WebCrate.folderBase(r.address().toString()));
				suggested.ifPresent(r -> out.println("Base: " + chosen.orElseThrow() + ", " + r.why()));
			}
			if (chosen.isEmpty() && !relative.isEmpty()) {
				err.println(relative.size() + (relative.size() == 1 ? " identifier is" : " identifiers are")
						+ " relative, e.g. " + String.join(", ", relative.stream().limit(3).map(Entity::getId).toList())
						+ ", and the crate says nothing of where it is published: give a --base to make them"
						+ " absolute against, or --anonymous");
				return Main.UNUSABLE;
			}
			if (chosen.filter(b -> "file".equalsIgnoreCase(b.getScheme())).isPresent() && !force) {
				err.println(chosen.get() + " only means something on this computer: a detached crate is one whose"
						+ " files are somewhere others can reach. Not detached (--force to use it anyway)");
				return Main.PROBLEMS;
			}
			Path target = output != null ? output
					: opened.folder().map(f -> f.resolve(detached.detachedName())).or(opened::metadata)
							.orElseGet(() -> Path.of(detached.detachedName()));
			boolean inPlace = opened.isFile(target);
			if (isMetadataFile(target) && !force) {
				err.println(target + " would be an attached crate again, its relative paths files in its folder:"
						+ " not written (-o another name, or --force)");
				return Main.PROBLEMS;
			}
			if (Files.exists(target) && !inPlace && !force) {
				err.println(target + " exists: not written over (--force to replace it)");
				return Main.PROBLEMS;
			}

			Map<String, String> renamed = chosen.map(b -> detached.absolutize(WebCrate.baseOf(b),
					b.getScheme().startsWith("http"), useDownloadAddresses)).orElse(Map.of());
			Optional<String> before = detached.getBase();
			if (recordBase) {
				chosen.ifPresent(b -> detached.setBase(Optional.of(b.toString())));
			}
			renamed.forEach((from, to) -> out.println("• " + from + " → " + to));
			out.println(renamed.isEmpty() ? "No identifiers to make absolute."
					: renamed.size() + (renamed.size() == 1 ? " identifier" : " identifiers") + " made absolute"
							+ chosen.map(b -> " against " + b).orElse("") + ".");
			boolean changed = !renamed.isEmpty() || !detached.getBase().equals(before);
			if (dryRun) {
				out.println("Not written (--dry-run).");
			} else if (inPlace && !changed) {
				out.println("Nothing written.");
			} else {
				SafeSave.write(target,
						Crate.writer(Crate.lineEnd(opened.content())).writeValueAsBytes(detached.toJson()));
				out.println("Written to " + target);
			}
			return 0;
		} finally {
			out.flush();
			err.flush();
		}
	}

	/** Whether a file's name makes the crate in it an attached one */
	static boolean isMetadataFile(Path file) {
		String name = file.getFileName() == null ? "" : file.getFileName().toString();
		return name.equals(Crate.RO_CRATE_METADATA_JSON) || name.equals(OpenedCrate.RO_CRATE_METADATA_JSONLD);
	}
}
