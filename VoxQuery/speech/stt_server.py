from flask import Flask, request, jsonify
import os, tempfile, whisper

app = Flask(__name__)
MODEL_NAME = os.getenv("WHISPER_MODEL", "base")
model = None

@app.get("/health")
def health():
    return {"service": "whisper-sidecar", "status": "UP", "model": MODEL_NAME}

@app.post("/transcribe")
def transcribe():
    global model
    audio = request.files.get("audio")
    if audio is None:
        return jsonify(error="multipart field 'audio' is required"), 400
    suffix = os.path.splitext(audio.filename or "recording.wav")[1] or ".wav"
    with tempfile.NamedTemporaryFile(suffix=suffix, delete=False) as tmp:
        audio.save(tmp.name)
        path = tmp.name
    try:
        if model is None:
            model = whisper.load_model(MODEL_NAME)
        result = model.transcribe(path)
        return jsonify(text=result.get("text", "").strip(), language=result.get("language"))
    finally:
        os.unlink(path)

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5001)
