from flask import Flask, request, send_file, jsonify
from piper import PiperVoice
import os, tempfile, wave, urllib.request

app = Flask(__name__)
MODEL_DIR = os.path.join(os.path.dirname(__file__), "models")
MODEL = os.path.join(MODEL_DIR, "en_US-lessac-medium.onnx")
CONFIG = MODEL + ".json"
MODEL_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx"
CONFIG_URL = MODEL_URL + ".json"
voice = None

def load_voice():
    global voice
    os.makedirs(MODEL_DIR, exist_ok=True)
    if not os.path.exists(MODEL): urllib.request.urlretrieve(MODEL_URL, MODEL)
    if not os.path.exists(CONFIG): urllib.request.urlretrieve(CONFIG_URL, CONFIG)
    if voice is None: voice = PiperVoice.load(MODEL, config_path=CONFIG)
    return voice

@app.get("/health")
def health():
    return {"service": "piper-sidecar", "status": "UP"}

@app.post("/synthesize")
def synthesize():
    text = (request.json or {}).get("text", "").strip()
    if not text: return jsonify(error="text is required"), 400
    output = tempfile.NamedTemporaryFile(suffix=".wav", delete=False)
    output.close()
    try:
        v = load_voice()
        with wave.open(output.name, "wb") as wav_file:
            v.synthesize(text, wav_file)
        return send_file(output.name, mimetype="audio/wav", as_attachment=True, download_name="voxquery-answer.wav")
    finally:
        # Flask sends the file after the response is built; leave temporary file for OS cleanup.
        pass

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5002)
