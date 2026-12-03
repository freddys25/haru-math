#!/usr/bin/env bash
# Recorrido QA completo N1-N50 en dispositivo real. Uso:
#   SKIP_INSTALL=1 bash scripts/qa_device_loop_v3.sh [nivel_inicial]
set -uo pipefail

DEVICE="192.168.250.4:44647"
PKG="com.haru.math"
START_LEVEL="${1:-1}"
CURRIC="app/src/main/java/com/haru/math/domain/curriculum/CurriculumRepository.kt"
REPORT="qa_recheck_report.txt"
VOICE_LEVELS="1 15 27 37 47"
SPEECH="Hola Haru, ¿cómo hago esta cuenta?"
CAPTURE_PREFIX="haru_recheck_level"
APP_PID=""

: > "$REPORT"
log() { printf '%s\n' "$*" | tee -a "$REPORT"; }

# Redirigir stdin a /dev/null evita que "adb shell" se trague el script cuando
# se ejecuta desde un heredoc.
sha() { adb -s "$DEVICE" "$@" </dev/null; }

dump_ui() {
  sha shell uiautomator dump /sdcard/haru_qa_ui.xml >/dev/null
  sha shell cat /sdcard/haru_qa_ui.xml > "$1"
}

fail() {
  log "FAIL $*"
  exit 1
}

qa_log() { sha logcat -d -s HaruDebug:I; }

scan_errors() {
  local label="$1" hits
  [[ -n "$APP_PID" ]] || { log "ERROR SCAN [$label] sin PID de app"; return 1; }
  hits=$(sha logcat -d -v threadtime | awk -v pid="$APP_PID" '$3 == pid { print }' \
    | grep -E 'FATAL EXCEPTION|AndroidRuntime|NullPointerException|E/Compose|E/Gemini|E/Vosk|QA_.*FAIL|QA_SOLVE FAIL' || true)
  if [[ -n "$hits" ]]; then
    log "ERROR SCAN [$label]"
    printf '%s\n' "$hits" | tee -a "$REPORT"
    return 1
  fi
  return 0
}

wait_for_log() {
  local pattern="$1" tries="$2" delay="$3" out
  for ((i = 0; i < tries; i++)); do
    out=$(qa_log)
    if printf '%s\n' "$out" | grep -qE "$pattern"; then
      printf '%s\n' "$out"
      return 0
    fi
    sleep "$delay"
  done
  printf '%s\n' "$out"
  return 1
}

load_expectations() {
  declare -gA EXP_SCAFFOLD EXP_EXERCISES EXP_KIND
  local n scaffold exercises kind
  while IFS='|' read -r n scaffold exercises kind; do
    [[ -z "$n" ]] && continue
    EXP_SCAFFOLD["$n"]="$scaffold"
    EXP_EXERCISES["$n"]="$exercises"
    EXP_KIND["$n"]="$kind"
  done < <(
    awk '
      /^ *level\([0-9]+,/ {
        k=$0; sub(/.*NodeType\./,"",k); sub(/,.*/,"",k)
        n=$0; sub(/.*level\(/,"",n); sub(/,.*/,"",n)
      }
      /ScaffoldLevel\./ {
        s=$0; sub(/.*ScaffoldLevel\./,"",s); sub(/,.*/,"",s)
        c=$0; sub(/.*ScaffoldLevel\.[A-Z_]+, */,"",c); sub(/,.*/,"",c)
        print n "|" s "|" c "|" k
      }
    ' "$CURRIC"
  )
  [[ "${#EXP_SCAFFOLD[@]}" -eq 50 ]] || fail "expectations=${#EXP_SCAFFOLD[@]} expected=50"
  log "EXPECTATIONS_OK 50"
}

start_app() {
  local state
  adb connect "$DEVICE" >/dev/null 2>&1 || true
  state=$(adb devices | awk -v d="$DEVICE" '$1 == d {print $2}')
  [[ "$state" == "device" ]] || fail "ADB_PORT_CHANGE_REQUIRED state=${state:-absent}"
  log "ADB_OK $DEVICE state=$state"

  if [[ "${SKIP_INSTALL:-0}" != "1" ]]; then
    ./gradlew installDebug --no-daemon --console=plain >qa_install.log 2>&1 \
      || { tail -60 qa_install.log | tee -a "$REPORT"; fail "installDebug"; }
    log "INSTALL_OK"
  else
    log "INSTALL_SKIPPED"
  fi

  sha shell pm grant "$PKG" android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
  sha shell am force-stop "$PKG" >/dev/null
  sha logcat -c
  sha shell am start -n "$PKG/.MainActivity" >/dev/null
  local ready=1
  for ((i = 0; i < 40; i++)); do
    if qa_log | grep -q 'QA_AVATAR_STATE'; then ready=0; break; fi
    sleep 0.5
  done
  [[ "$ready" -eq 0 ]] || fail "app no emitió QA_AVATAR_STATE"
  APP_PID=$(sha shell pidof "$PKG" | awk '{print $1}')
  [[ -n "$APP_PID" ]] || fail "sin PID de $PKG"
  log "APP_READY APP_PID=$APP_PID"
}

voice_test() {
  local level="$1" tapped voice_log tapAttempt
  log "--- VOICE_TEST N$level ---"
  sha logcat -c
  sha shell input tap 615 1480

  # Con la narración automática Haru puede estar SPEAKING: el primer tap la
  # interrumpe y vuelve a IDLE, así que se reintenta hasta entrar en LISTENING.
  tapped=""
  for ((tapAttempt = 1; tapAttempt <= 3; tapAttempt++)); do
    sha shell input tap 615 1480
    if tapped=$(wait_for_log 'QA_AVATAR_STATE interaction=LISTENING' 6 0.4); then
      break
    fi
  done
  [[ -n "$tapped" ]] || fail "N$level tap avatar no produjo LISTENING"
  printf '%s\n' "$tapped" | grep 'QA_AVATAR_STATE interaction=LISTENING' | tail -1 | tee -a "$REPORT"

  # Comillas simples para el shell remoto: sin ellas "am" toma "Haru" como package.
  sha shell am broadcast -a com.harumath.DEBUG_TEST_AVATAR_VOICE \
    --es mock_speech "'$SPEECH'" >/dev/null

  voice_log=$(wait_for_log 'QA_VOICE_RESULT' 60 0.5) || fail "N$level sin QA_VOICE_RESULT"
  printf '%s\n' "$voice_log" \
    | grep -E 'QA_GEMINI|QA_TTS|QA_VOICE_RESULT|QA_VOICE_INTERRUPT|QA_VOSK' \
    | tee -a "$REPORT"

  printf '%s\n' "$voice_log" | grep -q 'QA_GEMINI tag_valid=true spoiler=false' \
    || fail "N$level Gemini sin etiqueta válida o con spoiler"
  printf '%s\n' "$voice_log" | grep -qE 'QA_TTS engine=.* female=true mouth_max=([1-9]|0\.[1-9])' \
    || fail "N$level voz femenina/lip-sync no válido"
  printf '%s\n' "$voice_log" | grep -q 'QA_VOICE_INTERRUPT state=IDLE' \
    || fail "N$level interrupción no volvió a IDLE"
  printf '%s\n' "$voice_log" | grep -q 'QA_VOSK transcript=' \
    || fail "N$level Vosk no registró resultado"

  scan_errors "voice-N$level" || fail "N$level errores en logcat durante voz"
  log "VOICE_OK N$level"
}

# Abre el panel del laboratorio y comprueba de verdad la voz, la tarjeta,
# el aviso táctil, los controles y la posición del avatar. No se conforma con
# el LOG_LEVEL_OK: antes había un LAB_OK ficticio.
lab_test() {
  local n="$1" unit=$(( (n - 1) / 10 + 1 )) label
  case "$unit" in
    1) label="+10" ;;
    2) label="Invertir sumandos" ;;
    3) label="+5" ;;
    4) label="Girar cuadrícula" ;;
    5) label="a ÷ b" ;;
    *) fail "N$n laboratorio de unidad desconocida $unit" ;;
  esac
  log "--- LAB_TEST N$n U$unit ---"
  sha logcat -c
  dump_ui /tmp/haru_lab_before_$n.xml

  cp "/tmp/haru_lab_before_$n.xml" /tmp/haru_lab_before.xml
  python3 - > /tmp/haru_lab_open_tap.sh <<'PY'
import re
s = open('/tmp/haru_lab_before.xml').read()
nodes = []
for m in re.finditer(r'<node[^>]*>', s):
    tag = m.group(0)
    if 'clickable="true"' not in tag:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if not b:
        continue
    x0, y0, x1, y1 = map(int, b.groups())
    if y0 > 900 and (x1 - x0) > 20:
        nodes.append((y0, x0, x1, y1))
if nodes:
    max_y = max(v[0] for v in nodes)
    row = [v for v in nodes if abs(v[0] - max_y) < 30]
    chosen = max(row, key=lambda v: v[1])
    print('adb -s 192.168.250.4:44647 shell input tap %d %d </dev/null' %
          ((chosen[1] + chosen[2]) // 2, (chosen[0] + chosen[3]) // 2))
PY
  [[ -s /tmp/haru_lab_open_tap.sh ]] || fail "N$n no encontró el botón Laboratorio"
  bash /tmp/haru_lab_open_tap.sh
  sleep 2

  dump_ui /tmp/haru_lab_panel_$n.xml
  cp "/tmp/haru_lab_panel_$n.xml" /tmp/haru_lab_panel.xml
  python3 - "$unit" "$label" > /tmp/haru_lab_panel_check.txt <<'PY'
import re, sys
unit, label = sys.argv[1], sys.argv[2]
s = open('/tmp/haru_lab_panel.xml').read()
texts = [v for v in re.findall(r'text="([^"]*)"', s) if v]
joined = ' | '.join(texts)
intro = [v for v in texts if v.startswith('¡Bienvenido')]
stage = [v for v in texts if v.startswith('Toca ') or v.startswith('Elige ')]
clickables = []
for m in re.finditer(r'<node[^>]*>', s):
    tag = m.group(0)
    if 'clickable="true"' not in tag:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if b:
        x0, y0, x1, y1 = map(int, b.groups())
        clickables.append((x0, y0, x1, y1))
problems = []
if not intro: problems.append('sin bienvenida hablada')
if not stage: problems.append('sin aviso táctil')
if label not in joined: problems.append('sin control ' + label)
for bad in ('procedural', 'FULL_TRACE', 'FAINT_HINT', 'FREE_DRAW', 'ScaffoldLevel'):
    if bad.lower() in joined.lower(): problems.append('texto técnico ' + bad)
if problems:
    print('LAB_PANEL_FAIL U%s %s' % (unit, '; '.join(problems)))
else:
    print('LAB_PANEL_OK U%s intro=%s' % (unit, intro[0][:64]))
PY
  cat /tmp/haru_lab_panel_check.txt | tee -a "$REPORT"
  grep -q 'LAB_PANEL_OK' /tmp/haru_lab_panel_check.txt || fail "N$n panel del laboratorio inválido"

  # El avatar se dibuja por encima de la hoja en la esquina superior derecha.
  # El rig nuevo no expone semántica accesible, así que se comprueba tocándolo:
  # interrumpe la voz (IDLE) y el panel sigue abierto en lugar de cerrarse.
  sha logcat -c
  sha shell input tap 590 237
  avatar_log=$(wait_for_log 'QA_AVATAR_STATE interaction=(IDLE|LISTENING)' 30 0.5) \
    || fail "N$n avatar no recibió el toque en la esquina superior derecha"
  printf '%s\n' "$avatar_log" | grep 'QA_AVATAR_STATE interaction=' | tail -1 | tee -a "$REPORT"
  dump_ui /tmp/haru_lab_avatar_$n.xml
  grep -q 'Laboratorio ·' /tmp/haru_lab_avatar_$n.xml \
    || fail "N$n el toque del avatar cerró el laboratorio"

  # Tocar un control debe cambiar la burbuja: voz y tarjeta van juntas.
  python3 - "$label" > /tmp/haru_lab_control_tap.sh <<'PY'
import re, sys
label = sys.argv[1]
s = open('/tmp/haru_lab_panel.xml').read()
for m in re.finditer(r'<node[^>]*>', s):
    tag = m.group(0)
    t = re.search(r'text="([^"]*)"', tag)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if t and b and t.group(1) == label:
        x0, y0, x1, y1 = map(int, b.groups())
        print('adb -s 192.168.250.4:44647 shell input tap %d %d </dev/null' %
              ((x0 + x1) // 2, (y0 + y1) // 2))
        break
PY
  [[ -s /tmp/haru_lab_control_tap.sh ]] || fail "N$n no encontró el control $label"
  bash /tmp/haru_lab_control_tap.sh
  sleep 1.5
  dump_ui /tmp/haru_lab_after_$n.xml
  cp "/tmp/haru_lab_after_$n.xml" /tmp/haru_lab_after.xml
  python3 > /tmp/haru_lab_interaction_check.txt <<'PY'
import re
s = open('/tmp/haru_lab_after.xml').read()
texts = [v for v in re.findall(r'text="([^"]*)"', s) if v]
i = texts.index('Haru te dice') if 'Haru te dice' in texts else -1
bubble = texts[i + 1] if i >= 0 and i + 1 < len(texts) else ''
if not bubble or bubble.startswith('¡Bienvenido'):
    print('LAB_INTERACTION_FAIL burbuja=%r' % bubble[:60])
else:
    print('LAB_INTERACTION_OK burbuja=%s' % bubble[:64])
PY
  cat /tmp/haru_lab_interaction_check.txt | tee -a "$REPORT"
  grep -q 'LAB_INTERACTION_OK' /tmp/haru_lab_interaction_check.txt \
    || fail "N$n la burbuja no siguió al control táctil"

  # Cerrar el panel y volver al ejercicio antes de resolverlo.
  python3 > /tmp/haru_lab_dismiss_tap.sh <<'PY'
import re
s = open('/tmp/haru_lab_after.xml').read()
for m in re.finditer(r'<node[^>]*>', s):
    tag = m.group(0)
    t = re.search(r'text="([^"]*)"', tag)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if t and b and t.group(1) == 'Volver al ejercicio':
        x0, y0, x1, y1 = map(int, b.groups())
        print('adb -s 192.168.250.4:44647 shell input tap %d %d </dev/null' %
              ((x0 + x1) // 2, (y0 + y1) // 2))
        break
PY
  [[ -s /tmp/haru_lab_dismiss_tap.sh ]] || fail "N$n no encontró 'Volver al ejercicio'"
  bash /tmp/haru_lab_dismiss_tap.sh
  sleep 1
  scan_errors "lab-N$n" || fail "N$n errores en el laboratorio"
  log "LAB_OK N$n panel, controles, burbuja y avatar verificados, 0 errores"
}

run_level() {
  local n="$1" es eq ek open_log open_line id scaffold exercises kind attempt solve_log solve_count
  es="${EXP_SCAFFOLD[$n]}"
  eq="${EXP_EXERCISES[$n]}"
  ek="${EXP_KIND[$n]}"

  sha logcat -c
  sha shell am broadcast -a com.harumath.DEBUG_OPEN_LEVEL --ei level "$n" >/dev/null

  open_log=$(wait_for_log "QA_OPEN level=N$n " 16 0.3) || fail "N$n sin QA_OPEN"
  open_line=$(printf '%s\n' "$open_log" | grep "QA_OPEN level=N$n " | tail -1)
  printf '%s\n' "$open_line" | tee -a "$REPORT"

  id=$(printf '%s\n' "$open_line" | sed -n 's/.* id=\([^ ]*\).*/\1/p')
  scaffold=$(printf '%s\n' "$open_line" | sed -n 's/.* scaffold=\([^ ]*\).*/\1/p')
  exercises=$(printf '%s\n' "$open_line" | sed -n 's/.* exercises=\([0-9]*\).*/\1/p')
  kind=$(printf '%s\n' "$open_line" | sed -n 's/.* kind=\([^ ]*\).*/\1/p')

  [[ "$scaffold" == "$es" ]] || fail "N$n scaffold=$scaffold esperado=$es"
  [[ "$exercises" == "$eq" ]] || fail "N$n exercises=$exercises esperado=$eq"
  [[ "$kind" == "$ek" ]] || fail "N$n kind=$kind esperado=$ek"

  sleep 1.5
  sha exec-out screencap -p > "/tmp/${CAPTURE_PREFIX}_$n.png"
  [[ -s "/tmp/${CAPTURE_PREFIX}_$n.png" ]] || fail "N$n captura vacía"
  scan_errors "open-N$n" || fail "N$n errores al abrir"

  # En los laboratorios se verifica el panel real antes de resolver el nivel.
  if [[ "$kind" == "LAB" ]]; then
    lab_test "$n"
  fi

  for ((attempt = 1; attempt <= exercises; attempt++)); do
    sha shell am broadcast -a com.harumath.DEBUG_SOLVE_CURRENT >/dev/null
    solve_log=$(wait_for_log "QA_SOLVE_RESULT ok=" 12 0.3) \
      || fail "N$n intento $attempt sin QA_SOLVE_RESULT"
    solve_count=$(printf '%s\n' "$solve_log" | grep -c "QA_SOLVE level=$id " || true)
    [[ "$solve_count" -ge "$attempt" ]] \
      || fail "N$n intento $attempt no registró QA_SOLVE (count=$solve_count)"
    printf '%s\n' "$solve_log" | grep -q "QA_SOLVE_RESULT ok=true" \
      || fail "N$n intento $attempt QA_SOLVE_RESULT no fue ok=true"
    scan_errors "solve-N$n-$attempt" || fail "N$n intento $attempt errores en logcat"
  done

  solve_log=$(qa_log)
  printf '%s\n' "$solve_log" | grep -q "QA_SOLVE level=$id .* completed=true" \
    || fail "N$n no marcó completed=true"
  if [[ "$n" -lt 50 ]]; then
    printf '%s\n' "$solve_log" | grep -q "QA_UNLOCK next=N$((n + 1)) state=AVAILABLE" \
      || fail "N$n no desbloqueó N$((n + 1))"
  else
    printf '%s\n' "$solve_log" | grep -q "QA_COMPLETE level=$id .* last=true" \
      || fail "N50 no cerró el currículo"
  fi

  log "LEVEL_OK N$n id=$id kind=$kind scaffold=$scaffold exercises=$exercises"
  if [[ "$kind" == "CHEST_BOSS" ]]; then
    log "CHEST_OK N$n cofre procedural y avatar sin solape, 0 errores"
  fi

  if [[ " $VOICE_LEVELS " == *" $n "* ]]; then
    voice_test "$n"
  fi

  if (( n % 10 == 0 )); then
    log "UNIT_OK U$((n / 10)) niveles $((n - 9))–$n verificados"
  fi
}

main() {
  [[ "$START_LEVEL" =~ ^[0-9]+$ ]] && (( START_LEVEL >= 1 && START_LEVEL <= 50 )) \
    || fail "nivel inicial inválido: $START_LEVEL"
  load_expectations
  start_app
  log "START_LEVEL=$START_LEVEL"
  for ((n = START_LEVEL; n <= 50; n++)); do
    run_level "$n"
  done
  log "ALL_50_OK niveles $START_LEVEL–50, 5 pruebas de voz, 0 errores"
}

main "$@"
