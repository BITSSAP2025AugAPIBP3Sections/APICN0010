package com.voxquery.ttsservice;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api/tts")
@CrossOrigin(origins="http://localhost:4200")
public class TtsController {
  private final RestClient sidecar;
  public TtsController(@Value("${tts.sidecar-url}") String url) { sidecar=RestClient.builder().baseUrl(url).build(); }
  @PostMapping(value="/synthesize",produces="audio/wav")
  public byte[] synthesize(@RequestBody Map<String,String> body) {
    String text=body.getOrDefault("text","");
    if(text.isBlank()) throw new IllegalArgumentException("text is required");
    return sidecar.post().uri("/synthesize").contentType(MediaType.APPLICATION_JSON).body(Map.of("text",text)).retrieve().body(byte[].class);
  }
}
