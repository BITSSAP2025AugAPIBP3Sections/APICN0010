package com.voxquery.sttservice;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/stt")
@CrossOrigin(origins="http://localhost:4200")
public class SttController {
  private final RestClient sidecar;
  public SttController(@Value("${stt.sidecar-url}") String url) { sidecar=RestClient.builder().baseUrl(url).build(); }
  @PostMapping(value="/transcribe",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
  public Map<?,?> transcribe(@RequestParam("audio") MultipartFile audio) throws Exception {
    var body=new LinkedMultiValueMap<String,Object>();
    body.add("audio",new ByteArrayResource(audio.getBytes()) { public String getFilename(){return audio.getOriginalFilename()==null?"recording.wav":audio.getOriginalFilename();}});
    return sidecar.post().uri("/transcribe").contentType(MediaType.MULTIPART_FORM_DATA).body(body).retrieve().body(Map.class);
  }
}
