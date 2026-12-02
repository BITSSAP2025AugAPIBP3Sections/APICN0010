package com.voxquery.ragservice;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api/rag")
@CrossOrigin(origins = "http://localhost:4200")
public class RagController {
  private final JdbcTemplate jdbc;
  private final RestClient ollama;
  private final String embedModel, chatModel;

  public RagController(JdbcTemplate jdbc,
      @Value("${ollama.url}") String url,
      @Value("${ollama.embed-model}") String embedModel,
      @Value("${ollama.chat-model}") String chatModel) {
    this.jdbc=jdbc; this.ollama=RestClient.builder().baseUrl(url).build();
    this.embedModel=embedModel; this.chatModel=chatModel;
  }

  @SuppressWarnings("unchecked")
  private float[] embed(String prompt) {
    Map<String,Object> result=ollama.post().uri("/api/embeddings").body(Map.of("model",embedModel,"prompt",prompt)).retrieve().body(Map.class);
    List<Number> nums=(List<Number>)result.get("embedding");
    float[] vector=new float[nums.size()];
    for(int i=0;i<vector.length;i++) vector[i]=nums.get(i).floatValue();
    if(vector.length!=768) throw new IllegalStateException("Embedding model must return 768 dimensions.");
    return vector;
  }
  private String vector(float[] values) {
    StringJoiner j=new StringJoiner(",", "[", "]");
    for(float v:values) j.add(Float.toString(v));
    return j.toString();
  }

  @PostMapping("/answer")
  @SuppressWarnings("unchecked")
  public Map<String,Object> answer(@RequestBody Map<String,Object> request) {
    String query=Objects.toString(request.get("query"),"").trim();
    if(query.isBlank()) throw new IllegalArgumentException("query is required");
    String queryVector=vector(embed(query));
    List<Map<String,Object>> sources=jdbc.queryForList(
      "SELECT filename, page_number, chunk_text, 1 - (embedding <=> ?::vector) AS similarity FROM document_chunks ORDER BY embedding <=> ?::vector LIMIT 5",
      queryVector, queryVector);
    if(sources.isEmpty()) return Map.of("answer","No indexed document content was found. Upload a PDF first.","sources",List.of());
    StringBuilder context=new StringBuilder();
    for(Map<String,Object> source:sources) context.append("\n[Source: ").append(source.get("filename")).append(", page ").append(source.get("page_number")).append("]\n").append(source.get("chunk_text")).append("\n");
    String prompt="Answer the question using only the context below. If the context does not contain the answer, say so. Cite source filename and page number.\n\nCONTEXT:\n"+context+"\nQUESTION: "+query;
    Map<String,Object> response=ollama.post().uri("/api/chat")
      .body(Map.of("model",chatModel,"stream",false,"messages",List.of(Map.of("role","user","content",prompt))))
      .retrieve().body(Map.class);
    Map<String,Object> message=(Map<String,Object>)response.get("message");
    return Map.of("answer",Objects.toString(message.get("content"),"No answer generated."),"sources",sources);
  }
}
