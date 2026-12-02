import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';

type Source = { filename: string; page_number: number; chunk_text: string; similarity?: number };
type ChatMessage = { role: 'user'|'assistant'; text: string; sources?: Source[] };

@Component({
 selector: 'app-root', standalone: true, imports: [CommonModule, FormsModule],
 template: `
 <main class="shell">
  <header><div class="brand-mark">V</div><div><h1>VoxQuery</h1><p>Intelligent document assistant</p></div><span class="status">LOCAL AI WORKSPACE</span></header>
  <section class="intro"><div><span class="eyebrow">YOUR DOCUMENTS, IN CONVERSATION</span><h2>Ask your documents<br><em>anything.</em></h2><p>Upload PDFs and get grounded answers using semantic search and local AI.</p></div><div class="orb">✳</div></section>
  <section class="layout">
   <aside class="panel">
    <div class="panel-title"><div><span class="eyebrow">LIBRARY</span><h3>Your documents</h3></div><span class="count">{{documents.length}}</span></div>
    <label class="upload"><input type="file" accept="application/pdf,.pdf" (change)="upload($event)"><span class="upload-icon">＋</span><strong>Upload a PDF</strong><small>PDF files up to 25 MB</small></label>
    <p class="notice" *ngIf="uploadStatus">{{uploadStatus}}</p>
    <div class="doc-list"><div class="doc" *ngFor="let doc of documents"><span class="pdf">PDF</span><div><strong>{{doc.filename}}</strong><small>{{doc.chunksIndexed}} indexed chunks</small></div></div><p class="empty" *ngIf="!documents.length">Your uploaded documents will appear here.</p></div>
    <button class="refresh" (click)="loadDocuments()">Refresh library</button>
   </aside>
   <section class="panel chat-panel">
    <div class="panel-title"><div><span class="eyebrow">WORKSPACE</span><h3>Ask VoxQuery</h3></div><span class="live-dot">● Ready</span></div>
    <div class="conversation">
     <div class="welcome" *ngIf="!messages.length"><div class="spark">✳</div><h3>Start a conversation</h3><p>Ask a question about the PDFs in your library. VoxQuery will retrieve relevant passages before generating an answer.</p><div class="suggestions"><button (click)="question='Summarize the uploaded documents';send()">Summarize my documents ↗</button><button (click)="question='What are the key points?';send()">Find the key points ↗</button></div></div>
     <div class="message" *ngFor="let m of messages" [class.user]="m.role==='user'"><span class="avatar">{{m.role==='user'?'YOU':'V'}}</span><div class="bubble"><small>{{m.role==='user'?'YOU':'VOXQUERY'}}</small><p>{{m.text}}</p><div class="sources" *ngIf="m.sources?.length"><strong>Retrieved sources</strong><div *ngFor="let s of m.sources">{{s.filename}} · page {{s.page_number}}</div></div><button *ngIf="m.role==='assistant'" class="speak" (click)="speakLastAnswer()">▶ Listen to latest answer</button></div></div>
     <p class="working" *ngIf="loading">Searching documents and generating an answer…</p>
    </div>
    <div class="composer"><textarea [(ngModel)]="question" (keydown.enter)="onEnter($event)" placeholder="Ask a question about your documents…"></textarea><button class="voice" [class.recording]="recording" [disabled]="loading" (click)="toggleRecording()" [title]="recording?'Stop recording':'Ask by voice'">{{recording?'■':'🎙'}}</button><button class="send" [disabled]="loading || !question.trim()" (click)="send()">↑</button></div>
    <div class="composer-foot"><span>Powered by local Ollama models</span><span>Enter to send · Shift + Enter for new line</span></div>
    <audio *ngIf="audioUrl" [src]="audioUrl" controls class="audio-player"></audio>
   </section>
  </section>
  <footer>VOXQUERY · BITS API BOOTCAMP · RUNNING LOCALLY</footer>
 </main>`
})
export class AppComponent {
 documents: any[] = [];
 messages: ChatMessage[] = [];
 question = '';
 loading = false;
 uploadStatus = '';
 recording = false;
 private recorder?: MediaRecorder;
 private audioChunks: BlobPart[] = [];
 audioUrl = '';
 private lastAnswer = '';
 constructor(private http: HttpClient) { this.loadDocuments(); }
 loadDocuments() {
  this.http.get<any[]>('http://localhost:8081/api/documents').subscribe({next:v=>this.documents=v,error:()=>this.uploadStatus='Document service is not reachable yet.'});
 }
 upload(event: Event) {
  const input=event.target as HTMLInputElement;
  const file=input.files?.[0]; if(!file) return;
  const data=new FormData(); data.append('file',file);
  this.uploadStatus='Uploading and indexing PDF…';
  this.http.post<any>('http://localhost:8081/api/documents/upload',data).subscribe({
   next:r=>{this.uploadStatus=`Indexed ${r.chunksIndexed} chunks from ${r.filename}.`;this.loadDocuments();},
   error:e=>this.uploadStatus=e.error?.message || 'Upload failed. Check that the document service and Ollama are running.'
  });
  input.value='';
 }
 send() {
  const q=this.question.trim(); if(!q||this.loading)return;
  this.messages.push({role:'user',text:q}); this.question=''; this.loading=true;
  this.http.post<any>('http://localhost:8083/api/rag/answer',{query:q,debugMode:true}).subscribe({
   next:r=>{this.lastAnswer=r.answer;this.messages.push({role:'assistant',text:r.answer,sources:r.sources||[]});this.loading=false;},
   error:e=>{this.messages.push({role:'assistant',text:e.error?.message||'Could not generate an answer. Ensure documents are indexed and Ollama is running.'});this.loading=false;}
  });
 }
 async toggleRecording() {
  if (this.recording) { this.recorder?.stop(); this.recording=false; return; }
  if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
   this.uploadStatus='Audio recording is not supported by this browser.'; return;
  }
  try {
   const stream=await navigator.mediaDevices.getUserMedia({audio:true});
   this.audioChunks=[];
   this.recorder=new MediaRecorder(stream);
   this.recorder.ondataavailable=e=>{if(e.data.size)this.audioChunks.push(e.data);};
   this.recorder.onstop=()=>{
    const blob=new Blob(this.audioChunks,{type:this.recorder?.mimeType||'audio/webm'});
    const data=new FormData(); data.append('audio',blob,'question.webm');
    this.uploadStatus='Transcribing your question…';
    this.http.post<any>('http://localhost:8082/api/stt/transcribe',data).subscribe({
     next:r=>{this.question=r.text||'';this.uploadStatus='Voice transcription complete.';if(this.question.trim())this.send();},
     error:()=>this.uploadStatus='Transcription failed. Check that the STT service and Whisper sidecar are running.'
    });
    stream.getTracks().forEach(track=>track.stop());
   };
   this.recorder.start(); this.recording=true; this.uploadStatus='Recording… click the microphone again to stop.';
  } catch { this.uploadStatus='Microphone permission was denied or no microphone is available.'; }
 }
 speakLastAnswer() {
  if(!this.lastAnswer)return;
  this.http.post('http://localhost:8084/api/tts/synthesize',{text:this.lastAnswer},{responseType:'blob'}).subscribe({
   next:blob=>{if(this.audioUrl)URL.revokeObjectURL(this.audioUrl);this.audioUrl=URL.createObjectURL(blob);setTimeout(()=>document.querySelector<HTMLAudioElement>('.audio-player')?.play(),0);},
   error:()=>this.uploadStatus='Speech generation failed. Check that the TTS service and Piper sidecar are running.'
  });
 }
 onEnter(event: Event) {
  const e=event as KeyboardEvent;
  if(!e.shiftKey){e.preventDefault();this.send();}
 }
}
