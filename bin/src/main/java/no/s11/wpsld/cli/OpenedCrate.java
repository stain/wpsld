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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

import no.s11.wpsld.crate.Crate;
import no.s11.wpsld.crate.CrateDocument;
import no.s11.wpsld.crate.CrateReader;
import no.s11.wpsld.crate.CrateRetriever;
import no.s11.wpsld.crate.WebCrate;

/**
 * A crate given on the command line, as a folder or its metadata file, or
 * an http: or https: URL that leads to it (as File &gt; Open URL finds it,
 * see {@link CrateRetriever}; zips are not read yet), read
 *
 * @param metadata The metadata file; none for a crate from the web
 * @param folder   The folder of an attached crate (its metadata file named
 *                 ro-crate-metadata.json, or RO-Crate 1.0's .jsonld); none
 *                 for a detached one, or one from the web
 * @param web      Where a crate from the web is, and what its relative
 *                 <code>@id</code>s lead to there
 * @param content  The file as it was read
 * @param document The crate as read, with any problems
 */
record OpenedCrate(Optional<Path> metadata, Optional<Path> folder, Optional<WebCrate> web, byte[] content,
		CrateDocument document) {
	/** RO-Crate 1.0's name for the metadata file */
	static final String RO_CRATE_METADATA_JSONLD = "ro-crate-metadata.jsonld";

	/**
	 * @param retriever To retrieve the crate from the web, if given a URL
	 */
	static OpenedCrate open(String given, Supplier<CrateRetriever> retriever) throws IOException {
		if (isUrl(given)) {
			CrateRetriever.Retrieved retrieved;
			try {
				retrieved = retriever.get().retrieve(URI.create(given.strip()));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new InterruptedIOException("Interrupted retrieving " + given);
			}
			CrateDocument document = new CrateReader().read(new ByteArrayInputStream(retrieved.content()),
					retrieved.source().toString());
			Optional<WebCrate> web = document.crate().isPresent()
					? WebCrate.of(retrieved, document.context().getBase())
					: Optional.empty();
			return new OpenedCrate(Optional.empty(), Optional.empty(), web, retrieved.content(), document);
		}
		Path metadata = Path.of(given);
		if (Files.isDirectory(metadata)) {
			metadata = metadata.resolve(Crate.RO_CRATE_METADATA_JSON);
			if (!Files.exists(metadata) && Files.exists(metadata.getParent().resolve(RO_CRATE_METADATA_JSONLD))) {
				metadata = metadata.getParent().resolve(RO_CRATE_METADATA_JSONLD);
			}
		}
		String name = metadata.getFileName() == null ? "" : metadata.getFileName().toString();
		Optional<Path> folder = name.equals(Crate.RO_CRATE_METADATA_JSON) || name.equals(RO_CRATE_METADATA_JSONLD)
				? Optional.of(metadata.toAbsolutePath().getParent())
				: Optional.empty();
		byte[] content = Files.readAllBytes(metadata);
		return new OpenedCrate(Optional.of(metadata), folder, Optional.empty(), content,
				new CrateReader().read(new ByteArrayInputStream(content), metadata.toString()));
	}

	/** Whether a crate given is an http: or https: URL, rather than a file */
	static boolean isUrl(String given) {
		return given.strip().matches("(?i)https?://.*");
	}

	/** Where it was read from, for messages: its file, or the URL it came from in the end */
	String where() {
		return metadata.map(Path::toString).orElseGet(() -> document.source());
	}

	/** Whether this is the file it was read from */
	boolean isFile(Path file) throws IOException {
		return metadata.isPresent() && Files.exists(file) && Files.isSameFile(file, metadata.get());
	}
}
