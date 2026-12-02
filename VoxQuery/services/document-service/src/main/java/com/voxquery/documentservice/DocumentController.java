package com.voxquery.documentservice;

import java.io.IOException;
import java.util.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
@CrossOrigin(origins = "http://localhost:4200")
public class DocumentController {
  private final JdbcTemplate jdbc;
  private final OllamaClient ollama;
  public DocumentController(JdbcTemplate jdbc, OllamaClient ollama) { this.jdbc=jdbc; this.ollama=ollama; }

  @PostMapping(value="/upload", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
  public Map<String,Object> upload(@RequestParam("file") MultipartFile file) throws IOException {
    if (file.isEmpty() || !Objects.requireNonNullElse(file.getOriginalFilename(),"").toLowerCase().endsWith(".pdf"))
      throw new IllegalArgumentException("Please upload a non-empty PDF file.");
    UUID documentId = UUID.randomUUID();
    int chunks = 0;
    try (var pdf = Loader.loadPDF(file.getBytes())) {
      PDFTextStripper stripper = new PDFTextStripper();
      for (int page=1; page<=pdf.getNumberOfPages(); page++) {
        stripper.setStartPage(page); stripper.setEndPage(page);
        String text = stripper.getText(pdf).replaceAll("\\s+", " ").trim();
        for (int start=0; start<text.length(); start+=1000) {
          String chunk = text.substring(start, Math.min(start+1200,text.length())).trim();
          if (chunk.length()<40) continue;
          float[] embedding = ollama.embed(chunk);
          jdbc.update("INSERT INTO document_chunks(document_id,filename,page_number,chunk_text,embedding) VALUES (?,?,?,?,?::vector)",
            documentId, file.getOriginalFilename(), page, chunk, OllamaClient.toVector(embedding));
          chunks++;
        }
      }
    }
    if (chunks==0) throw new IllegalArgumentException("No readable text was found in the PDF. Scanned PDFs need OCR.");
    return Map.of("documentId",documentId.toString(),"filename",file.getOriginalFilename(),"chunksIndexed",chunks,"status","INDEXED");
  }

  @GetMapping
  public List<Map<String,Object>> list() {
    return jdbc.queryForList("SELECT document_id AS \"documentId\", filename, COUNT(*) AS \"chunksIndexed\", MAX(created_at) AS \"indexedAt\" FROM document_chunks GROUP BY document_id, filename ORDER BY MAX(created_at) DESC");
  }
}
