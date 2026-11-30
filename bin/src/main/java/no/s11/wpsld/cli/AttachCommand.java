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
import no.s11.wpsld.crate.CrateFolder;
import no.s11.wpsld.crate.SafeSave;
import no.s11.wpsld.crate.WebCrate;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Spec;

/**
 * wpsld-cli attach: Crate &gt; Attach… to a folder, and saving the crate
 * there as <code>ro-crate-metadata.json</code>, which is what attaches it on
 * disk; first making the <code>@id</code>s that detaching made absolute
 * relative again. What the editor asks about first (a folder with none of the
 * crate's files, another crate's metadata written over) is refused here unless
 * --force, writing nothing.
 */
@Command(name = "attach", mixinStandardHelpOptions = true,
		description = { "Attach a crate to a folder, as wpsld's Crate > Attach… and Save As do: write its metadata"
				+ " there as ro-crate-metadata.json, so that its relative @ids are the folder's files. The crate"
				+ " given is not changed, unless it is that file.",
				"The @ids inside a base are first made relative to it again, the reverse of detach: the base given"
						+ " with --base, else for a crate from the web where its relative @ids lead there, else the"
						+ " crate's @base, else its root's @id if that is an address. Files are not downloaded.",
				"Nothing is written if, unless --force, none of the crate's files are in the folder, or it has"
						+ " another crate's ro-crate-metadata.json." })
final class AttachCommand implements Callable<Integer> {
	/** At most this many of the folder's files are listed, as in the editor */
	private static final int MAX_FILES = 10_000;

	@ParentCommand
	private Main main;
	@Spec
	private CommandSpec spec;

	@Parameters(index = "0", paramLabel = "CRATE", description = "The crate's folder, its metadata file, or an"
			+ " https: URL that leads to it")
	private String crate;

	@Parameters(index = "1", arity = "0..1", paramLabel = "FOLDER",
			description = "The folder with the crate's files; by default the one its metadata file is in (for a"
					+ " crate from the web, it has to be given)")
	private Path folder;

	@Option(names = { "-b", "--base" }, paramLabel = "URI",
			description = "The address the @ids to make relative are in, e.g. where the crate was detached against")
	private String base;

	@Option(names = "--keep-absolute", description = "Make no @ids relative")
	private boolean keepAbsolute;

	@Option(names = "--force", description = "Attach to a folder with none of the crate's files, or write over its"
			+ " ro-crate-metadata.json")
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
			Crate attached = opened.document().crate().get();
			if (folder == null && opened.metadata().isEmpty()) {
				err.println("A crate from the web has no folder here: give the FOLDER to attach it to");
				return Main.UNUSABLE;
			}
			Path into = (folder != null ? folder : opened.metadata().get().toAbsolutePath().getParent())
					.toAbsolutePath().normalize();
			if (!Files.isDirectory(into)) {
				err.println(into + " is not a folder");
				return Main.UNUSABLE;
			}
			if (keepAbsolute && base != null) {
				err.println("Either --base or --keep-absolute, not both");
				return Main.UNUSABLE;
			}
			Optional<URI> relativeTo = Optional.empty();
			if (base != null) {
				relativeTo = WebCrate.folderBase(base);
				if (relativeTo.isEmpty()) {
					err.println(base + " is not an https:, http:, arcp: or file: address");
					return Main.UNUSABLE;
				}
			} else if (!keepAbsolute) {
				relativeTo = opened.web().flatMap(WebCrate::base)
						.or(() -> attached.getBase().flatMap(WebCrate::folderBase))
						.or(() -> Optional.of(attached.getRoot().getId()).filter(Crate::isAbsolute)
								.flatMap(WebCrate::folderBase));
			}
			Path target = into.resolve(Crate.RO_CRATE_METADATA_JSON);
			boolean inPlace = opened.isFile(target);
			for (Path other : List.of(target, into.resolve(OpenedCrate.RO_CRATE_METADATA_JSONLD))) {
				if (Files.exists(other) && !opened.isFile(other) && !force) {
					err.println(into + " has a crate's " + other.getFileName() + " already: not "
							+ (other.equals(target) ? "written over" : "attached beside it") + " (--force to anyway)");
					return Main.PROBLEMS;
				}
			}

			Optional<String> before = attached.getBase();
			Map<String, String> renamed = relativeTo.map(attached::relativize).orElse(Map.of());
			// What the @base said is now where the crate is
			if (relativeTo.isPresent() && before.flatMap(WebCrate::folderBase).equals(relativeTo)) {
				attached.setBase(Optional.empty());
			}
			CrateFolder.Match match = CrateFolder.match(attached, into, MAX_FILES);
			if (match.elsewhere() && !force) {
				err.println("None of the crate's " + match.absent().size()
						+ (match.absent().size() == 1 ? " file is" : " files are") + " in " + into + ", e.g. "
						+ String.join(", ", match.absent().stream().limit(3).toList())
						+ (opened.web().flatMap(WebCrate::base).isPresent()
								? ": not attached (download them there from " + opened.web().get().base().get()
										+ " first, or --force to attach anyway)"
								: ": not attached (--force to attach anyway)"));
				return Main.PROBLEMS;
			}

			renamed.forEach((from, to) -> out.println("• " + from + " → " + to));
			if (!renamed.isEmpty()) {
				out.println(renamed.size() + (renamed.size() == 1 ? " identifier" : " identifiers")
						+ " made relative to " + relativeTo.get() + ".");
			}
			int parts = match.present().size() + match.absent().size();
			out.println(parts == 0 ? "The crate describes no files in a folder."
					: match.present().size() + " of the crate's " + parts + (parts == 1 ? " file is" : " files are")
							+ " in " + into + (match.absent().isEmpty() ? "."
									: "; e.g. " + String.join(", ", match.absent().stream().limit(3).toList())
											+ (match.absent().size() == 1 ? " is" : " are") + " not."));
			if (!match.undescribed().isEmpty()) {
				out.println("Warning: the folder has " + match.undescribed().size()
						+ (match.undescribed().size() == 1 ? " file" : " files") + " the crate doesn't describe, e.g. "
						+ String.join(", ", match.undescribed().stream().limit(3).toList()) + ".");
			}
			if (!attached.getRoot().getId().equals(Crate.ROOT_ID)) {
				out.println("Warning: the root data entity is " + attached.getRoot().getId()
						+ ", not ./, as an attached crate's should be (--base its address to make it ./)");
			}
			boolean changed = !renamed.isEmpty() || !attached.getBase().equals(before);
			if (dryRun) {
				out.println("Not written (--dry-run).");
			} else if (inPlace && !changed) {
				out.println("Attached already: nothing written.");
			} else {
				SafeSave.write(target,
						Crate.writer(Crate.lineEnd(opened.content())).writeValueAsBytes(attached.toJson()));
				out.println("Written to " + target);
			}
			return 0;
		} finally {
			out.flush();
			err.flush();
		}
	}
}
