#!/usr/bin/env python3
"""Avatar 7C — Auditoría visual headless con Gemini 2.5 Flash.

Renderiza 3 estados del avatar 2.5D de Haru (IDLE, SPEAKING,
CELEBRACION_NIVEL) a partir de las 7 capas full-frame, calcula el desfase
frente a haru_base_ref.png y envía cada frame a Gemini para auditoría de
rigging 2D.

La clave Gemini se lee EXCLUSIVAMENTE de la variable de entorno
GEMINI_API_KEY. Nunca se escribe en este archivo.
"""
import os, sys, json, base64, hashlib, urllib.request, urllib.error
from datetime import datetime

from PIL import Image, ImageChops

ASSETS = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "..", "app", "src", "main", "assets", "avatar", "demo_web", "assets",
)
ASSETS = os.path.normpath(ASSETS)
OUT_DIR = "/tmp/avatar_7c_frames"
W, H = 1376, 768

# Orden de compositing (fondo -> frente)
BASE_STACK = [
    "cabello_trasero.png",
    "cuerpo_base.png",
    "brazo_varita.png",
    "cabeza_rostro.png",
]
FRONT_HAIR = "cabello_frontal.png"
MOUTH = "boca_abierta.png"
EYES_CLOSED = "ojos_cerrados.png"
REF = "haru_base_ref.png"

# gemini-2.5-flash fue retirado para cuentas nuevas; el reemplazo recomendado
# es gemini-3.5-flash (o gemini-3.5-flash-lite). Configurable por entorno.
GEMINI_MODEL = os.environ.get("GEMINI_MODEL", "gemini-3.5-flash")

GEMINI_PROMPT = """Eres un auditor experto de rigging 2D para un avatar animado estilo VTuber.
Analiza la imagen adjunta del avatar de Haru (lienzo 1376x768) y entrega una
auditoría técnica CONCISA pero ESPECÍFICA. Responde en español.

Evalúa:
1. ALINEACIÓN DE PIVOTES y anatomía:
   - ¿El cuello queda alineado con la cabeza y el torso? (pivote esperado cuello: x=51.5%, y=26.5%)
   - ¿Los hombros están a la altura correcta? (pivote esperado: x=41.1%, y=36.4%)
   - ¿La cadera/torso está centrada? (pivote esperado: x=51.0%, y=64.7%)
   - ¿Hay desplazamiento visible de la cabeza respecto al cuerpo?
2. CONTINUIDAD DE CAPAS:
   - ¿Se ven huecos, costuras o bordes duros entre cabello_trasero, cabeza_rostro,
     cabello_frontal, ojos y boca?
   - ¿Hay extremidades duplicadas (dos brazos, dos manos) entre cuerpo_base y brazo_varita?
3. DESFASE frente a la referencia haru_base_ref.png (si se incluye comparativa):
   - Estimación de desplazamiento máximo en píxeles.
4. RECOMENDACIONES NUMÉRICAS concretas:
   - neckPivotX, neckPivotY, shoulderPivotX, shoulderPivotY (fracción 0-1)
   - headRoll (grados), armRaise (px)

Devuelve un informe en Markdown breve con secciones y, al final, un bloque
```json con las claves: neckPivotX, neckPivotY, shoulderPivotX, shoulderPivotY,
headRoll, armRaise, duplicated_arms (bool), layer_gaps (lista), max_offset_px (int).
"""


def load_rgba(name):
    return Image.open(os.path.join(ASSETS, name)).convert("RGBA")


def composite(stack, overlay_eyes=False, overlay_mouth=False):
    """Compone las capas full-frame en orden con alpha blending."""
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for name in stack:
        canvas = Image.alpha_composite(canvas, load_rgba(name))
    if overlay_eyes:
        canvas = Image.alpha_composite(canvas, load_rgba(EYES_CLOSED))
    if overlay_mouth:
        canvas = Image.alpha_composite(canvas, load_rgba(MOUTH))
    canvas = Image.alpha_composite(canvas, load_rgba(FRONT_HAIR))
    return canvas


def render_states():
    """Renderiza IDLE, SPEAKING, CELEBRACION_NIVEL y devuelve rutas de PNG."""
    os.makedirs(OUT_DIR, exist_ok=True)
    frames = {}

    # IDLE: ojos abiertos (sin overlay), boca cerrada (sin overlay)
    idle = composite(BASE_STACK, overlay_eyes=False, overlay_mouth=False)
    frames["IDLE"] = os.path.join(OUT_DIR, "frame_idle.png")
    idle.save(frames["IDLE"])

    # SPEAKING: boca abierta
    speaking = composite(BASE_STACK, overlay_eyes=False, overlay_mouth=True)
    frames["SPEAKING"] = os.path.join(OUT_DIR, "frame_speaking.png")
    speaking.save(frames["SPEAKING"])

    # CELEBRACION_NIVEL: ojos cerrados (feliz) + boca abierta
    celeb = composite(BASE_STACK, overlay_eyes=True, overlay_mouth=True)
    frames["CELEBRACION_NIVEL"] = os.path.join(OUT_DIR, "frame_celebracion.png")
    celeb.save(frames["CELEBRACION_NIVEL"])

    return frames, {"IDLE": idle, "SPEAKING": speaking, "CELEBRACION_NIVEL": celeb}


def diff_vs_ref(frame):
    """Calcula desfase aproximado vs haru_base_ref.png (bounding box del diff)."""
    ref = load_rgba(REF)
    # Comparar solo canales RGB del área con alpha en ambas
    fr = frame.convert("RGB")
    rf = ref.convert("RGB")
    diff = ImageChops.difference(fr, rf)
    bbox = diff.getbbox()
    # Métrica simple de píxeles distintos
    gray = diff.convert("L")
    hist = gray.histogram()
    changed = sum(hist[16:])  # píxeles con diferencia > 15
    total = W * H
    return {
        "diff_bbox": bbox,
        "changed_pixels": changed,
        "changed_pct": round(100.0 * changed / total, 2),
    }


def call_gemini(image_path, extra_context=""):
    key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not key:
        return {"error": "GEMINI_API_KEY no está en el entorno"}
    with open(image_path, "rb") as f:
        b64 = base64.b64encode(f.read()).decode("utf-8")
    h = hashlib.sha256(b64.encode()).hexdigest()[:16]
    url = ("https://generativelanguage.googleapis.com/v1beta/models/"
           + GEMINI_MODEL + ":generateContent?key=" + key)
    text = GEMINI_PROMPT + ("\n\nContexto adicional: " + extra_context if extra_context else "")
    payload = {
        "contents": [{"role": "user", "parts": [
            {"text": text},
            {"inlineData": {"mimeType": "image/png", "data": b64}},
        ]}],
        "generationConfig": {"temperature": 0.1, "maxOutputTokens": 4096,
                             "thinkingConfig": {"thinkingBudget": 0}},
    }
    try:
        req = urllib.request.Request(
            url, data=json.dumps(payload).encode("utf-8"),
            headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=60) as resp:
            result = json.loads(resp.read().decode("utf-8"))
        cand = result.get("candidates", [])
        if not cand:
            return {"error": "Gemini no devolvió candidatos", "raw": result}
        parts = cand[0].get("content", {}).get("parts", [])
        text_out = "".join(p.get("text", "") for p in parts)
        return {"cache": h, "text": text_out}
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", "replace")[:400]
        return {"error": f"HTTP {e.code}: {e.reason}", "body": body}
    except Exception as e:
        return {"error": str(e)}


def main():
    print("=" * 70)
    print("AVATAR 7C — AUDITORÍA VISUAL HEADLESS (Gemini 2.5 Flash)")
    print("=" * 70)
    print(f"Assets: {ASSETS}")
    print(f"Timestamp: {datetime.now().isoformat()}\n")

    # Verificar assets
    missing = []
    for n in BASE_STACK + [FRONT_HAIR, MOUTH, EYES_CLOSED, REF]:
        if not os.path.isfile(os.path.join(ASSETS, n)):
            missing.append(n)
    if missing:
        print("❌ Faltan assets:", missing)
        sys.exit(1)
    print("✓ 7 capas + referencia encontradas\n")

    frames, imgs = render_states()
    print("✓ Frames renderizados:")
    for state, path in frames.items():
        print(f"   {state}: {path}")

    print("\n--- Desfase vs haru_base_ref.png ---")
    diffs = {}
    for state, img in imgs.items():
        d = diff_vs_ref(img)
        diffs[state] = d
        print(f"   {state}: bbox={d['diff_bbox']} cambió={d['changed_pct']}% "
              f"({d['changed_pixels']} px)")

    print("\n--- Análisis Gemini por estado ---")
    reports = {}
    import time
    for state, path in frames.items():
        print(f"\n>>> {state} ...")
        ctx = (f"Estado emocional: {state}. "
               f"Desfase vs referencia medido: bbox={diffs[state]['diff_bbox']}, "
               f"{diffs[state]['changed_pct']}% de píxeles distintos.")
        res = None
        for attempt in range(4):
            res = call_gemini(path, ctx)
            if "error" not in res:
                break
            # reintentar solo en errores transitorios
            if "503" in res.get("error", "") or "UNAVAILABLE" in res.get("body", ""):
                print(f"   … 503 transitorio, reintento {attempt+1}/4 en {2*(attempt+1)}s")
                time.sleep(2 * (attempt + 1))
            else:
                break
        reports[state] = res
        if "error" in res:
            print(f"   ❌ {res['error']}")
            if "body" in res:
                print(f"   body: {res['body']}")
        else:
            print(res["text"])

    # Guardar reporte completo
    out_report = os.path.join(OUT_DIR, "reporte_gemini.json")
    with open(out_report, "w", encoding="utf-8") as f:
        json.dump({"frames": frames, "diffs": diffs, "reports": reports}, f,
                  ensure_ascii=False, indent=2)
    print(f"\n✓ Reporte guardado en {out_report}")


if __name__ == "__main__":
    main()
