package com.voxquery.documentservice;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OllamaClient {
  private final RestClient client;
  private final String model;
  public OllamaClient(@Value("${ollama.url}") String url,
      @Value("${ollama.embed-model}") String model) {
    this.client = RestClient.builder().baseUrl(url).build();
    this.model = model;
  }
  @SuppressWarnings("unchecked")
  public float[] embed(String text) {
    Map<String,Object> response = client.post().uri("/api/embeddings")
      .body(Map.of("model", model, "prompt", text)).retrieve().body(Map.class);
    List<Number> values = (List<Number>) response.get("embedding");
    float[] result = new float[values.size()];
    for (int i=0;i<values.size();i++) result[i]=values.get(i).floatValue();
    if (result.length != 768) throw new IllegalStateException("Expected 768 embedding dimensions, got "+result.length);
    return result;
  }
  public static String toVector(float[] vector) {
    StringJoiner joiner = new StringJoiner(",", "[", "]");
    for (float value : vector) joiner.add(Float.toString(value));
    return joiner.toString();
  }
}
