package com.searchflow.ingestion.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.ContentHandler;

import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Component
public class DocumentParser {

    private final Tika tika;
    private final Parser parser;

    public DocumentParser() {
        this.tika = new Tika();
        this.parser = new AutoDetectParser();
    }

    public String parseContent(MultipartFile file) throws IOException {
        log.debug("Parsing file content: name={}, contentType={}", file.getOriginalFilename(), file.getContentType());

        try (InputStream stream = file.getInputStream()) {
            // Use Tika's simple parse for quick text extraction
            String content = tika.parseToString(stream);

            if (content == null || content.isBlank()) {
                log.warn("No content extracted from file: {}", file.getOriginalFilename());
                return "";
            }

            log.debug("Extracted {} characters from file: {}", content.length(), file.getOriginalFilename());
            return content.trim();
        } catch (TikaException e) {
            log.error("Failed to parse file with Tika: {}", file.getOriginalFilename(), e);
            throw new IOException("Failed to parse file: " + file.getOriginalFilename(), e);
        }
    }

    public String parseContent(InputStream stream, String contentType) throws IOException {
        log.debug("Parsing stream content: contentType={}", contentType);

        try {
            Metadata metadata = new Metadata();
            if (contentType != null) {
                metadata.set(Metadata.CONTENT_TYPE, contentType);
            }

            ContentHandler handler = new BodyContentHandler(10 * 1024 * 1024); // 10MB limit
            ParseContext context = new ParseContext();
            context.set(Parser.class, parser);

            parser.parse(stream, handler, metadata, context);
            String content = handler.toString();

            log.debug("Extracted {} characters from stream", content.length());
            return content.trim();
        } catch (TikaException | org.xml.sax.SAXException e) {
            log.error("Failed to parse stream content", e);
            throw new IOException("Failed to parse stream content", e);
        }
    }

    public DocumentMetadata extractMetadata(MultipartFile file) throws IOException {
        log.debug("Extracting metadata from file: {}", file.getOriginalFilename());

        try (InputStream stream = file.getInputStream()) {
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();
            context.set(Parser.class, parser);

            ContentHandler handler = new BodyContentHandler(0); // Discard content
            parser.parse(stream, handler, metadata, context);

            DocumentMetadata docMetadata = new DocumentMetadata();
            docMetadata.setContentType(metadata.get(Metadata.CONTENT_TYPE));
            docMetadata.setTitle(metadata.get(Metadata.TITLE));
            docMetadata.setAuthor(metadata.get(Metadata.AUTHOR));
            docMetadata.setCreated(metadata.get(Metadata.CREATION_DATE));
            docMetadata.setModified(metadata.get(Metadata.DATE));
            docMetadata.setPageCount(metadata.get(Metadata.N_PAGES));
            docMetadata.setWordCount(metadata.get(Metadata.WORD_COUNT));
            docMetadata.setLanguage(metadata.get(Metadata.LANGUAGE));

            // Copy all metadata entries
            String[] names = metadata.names();
            for (String name : names) {
                docMetadata.getRawMetadata().put(name, metadata.get(name));
            }

            return docMetadata;
        } catch (TikaException | org.xml.sax.SAXException e) {
            log.error("Failed to extract metadata from file: {}", file.getOriginalFilename(), e);
            throw new IOException("Failed to extract metadata", e);
        }
    }

    public String detectContentType(MultipartFile file) throws IOException {
        try (InputStream stream = file.getInputStream()) {
            return tika.detect(stream, file.getOriginalFilename());
        }
    }

    public record DocumentMetadata(
            String contentType,
            String title,
            String author,
            String created,
            String modified,
            String pageCount,
            String wordCount,
            String language,
            java.util.Map<String, String> rawMetadata
    ) {
        public DocumentMetadata() {
            this(null, null, null, null, null, null, null, null, new java.util.HashMap<>());
        }
    }
}
