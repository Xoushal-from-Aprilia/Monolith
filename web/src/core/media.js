// Photos, videos and voice messages made in the browser, in the formats the phone expects:
// photos JPEG at most 1280 px, videos with a small first frame, voice as AAC (m4a) where possible.
import { b64encode } from "./util.js";

export const MAX_FILE = 8_000_000;

function loadImage(blob) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(blob);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve(img);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error("image"));
    };
    img.src = url;
  });
}

function canvasBlob(canvas, type, q) {
  return new Promise((resolve) => canvas.toBlob((b) => resolve(b), type, q));
}

/** {blob, w, h}: JPEG, the long side at most [maxDim] (the browser already applies the photo's rotation) */
export async function compressImage(file, maxDim = 1280, quality = 0.72) {
  const img = await loadImage(file);
  const w0 = img.naturalWidth;
  const h0 = img.naturalHeight;
  const k = Math.min(1, maxDim / Math.max(w0, h0));
  const w = Math.max(1, Math.round(w0 * k));
  const h = Math.max(1, Math.round(h0 * k));
  const c = document.createElement("canvas");
  c.width = w;
  c.height = h;
  const g = c.getContext("2d");
  g.fillStyle = "#fff";
  g.fillRect(0, 0, w, h);
  g.drawImage(img, 0, 0, w, h);
  const blob = await canvasBlob(c, "image/jpeg", quality);
  return { blob, w, h };
}

/** {dur (ms), w, h, tb (base64 jpeg of the first frame)} */
export function videoInfo(file) {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const v = document.createElement("video");
    v.muted = true;
    v.playsInline = true;
    v.preload = "auto";
    let done = false;
    const finish = (info) => {
      if (done) return;
      done = true;
      URL.revokeObjectURL(url);
      resolve(info);
    };
    const timer = setTimeout(() => finish({ dur: 0, w: 0, h: 0, tb: "" }), 8000);
    v.onloadeddata = () => {
      try {
        v.currentTime = Math.min(0.1, (v.duration || 1) / 2);
      } catch {}
    };
    v.onseeked = async () => {
      clearTimeout(timer);
      const w = v.videoWidth;
      const h = v.videoHeight;
      let tb = "";
      try {
        const k = Math.min(1, 360 / Math.max(w, h));
        const c = document.createElement("canvas");
        c.width = Math.max(1, Math.round(w * k));
        c.height = Math.max(1, Math.round(h * k));
        c.getContext("2d").drawImage(v, 0, 0, c.width, c.height);
        const b = await canvasBlob(c, "image/jpeg", 0.55);
        if (b) tb = b64encode(new Uint8Array(await b.arrayBuffer()));
      } catch {}
      finish({ dur: Math.round((v.duration || 0) * 1000), w, h, tb });
    };
    v.onerror = () => {
      clearTimeout(timer);
      finish({ dur: 0, w: 0, h: 0, tb: "" });
    };
    v.src = url;
  });
}

/** a voice message being recorded: start(), then stop() -> {blob, dur} */
export class VoiceRecorder {
  static supported() {
    return !!(navigator.mediaDevices?.getUserMedia && window.MediaRecorder);
  }

  async start(onLevel) {
    this.stream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } });
    const types = ["audio/mp4;codecs=mp4a.40.2", "audio/mp4", "audio/aac", "audio/webm;codecs=opus", "audio/webm", "audio/ogg;codecs=opus"];
    const type = types.find((t) => MediaRecorder.isTypeSupported?.(t));
    this.rec = new MediaRecorder(this.stream, type ? { mimeType: type, audioBitsPerSecond: 48000 } : undefined);
    this.parts = [];
    this.rec.ondataavailable = (e) => e.data && e.data.size && this.parts.push(e.data);
    this.started = performance.now();
    this.rec.start(250);
    if (onLevel) {
      try {
        const ac = new (window.AudioContext || window.webkitAudioContext)();
        const src = ac.createMediaStreamSource(this.stream);
        const an = ac.createAnalyser();
        an.fftSize = 512;
        src.connect(an);
        const buf = new Uint8Array(an.fftSize);
        this.ac = ac;
        const tick = () => {
          if (!this.rec || this.rec.state === "inactive") return;
          an.getByteTimeDomainData(buf);
          let peak = 0;
          for (const x of buf) peak = Math.max(peak, Math.abs(x - 128));
          onLevel(peak / 128, performance.now() - this.started);
          this.raf = requestAnimationFrame(tick);
        };
        tick();
      } catch {}
    }
  }

  stop(cancel = false) {
    return new Promise((resolve) => {
      const rec = this.rec;
      const end = () => {
        this.stream?.getTracks().forEach((t) => t.stop());
        try {
          this.ac?.close();
        } catch {}
        cancelAnimationFrame(this.raf);
        const dur = Math.round(performance.now() - this.started);
        if (cancel || !this.parts.length) return resolve(null);
        const blob = new Blob(this.parts, { type: rec.mimeType || "audio/mp4" });
        resolve({ blob, dur });
      };
      if (!rec || rec.state === "inactive") return end();
      rec.onstop = end;
      try {
        rec.stop();
      } catch {
        end();
      }
    });
  }
}

/** the file kinds the phone knows by their extension */
export function guessMime(name) {
  const e = (name.split(".").pop() || "").toLowerCase();
  return (
    {
      pdf: "application/pdf", jpg: "image/jpeg", jpeg: "image/jpeg", png: "image/png", gif: "image/gif", webp: "image/webp",
      mp3: "audio/mpeg", m4a: "audio/mp4", ogg: "audio/ogg", wav: "audio/wav", mp4: "video/mp4", mov: "video/quicktime",
      txt: "text/plain", csv: "text/csv", zip: "application/zip", doc: "application/msword",
      docx: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      xlsx: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      pptx: "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    }[e] || "application/octet-stream"
  );
}

export function mimeOfKind(kind, ex) {
  if (kind === "photo") return "image/jpeg";
  if (kind === "voice") return "audio/mp4";
  if (kind === "video") return "video/mp4";
  if (kind === "sticker") return "image/webp";
  return ex?.mime || "application/octet-stream";
}
