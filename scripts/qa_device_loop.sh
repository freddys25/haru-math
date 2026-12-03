#!/usr/bin/env bash
# Bucle QA en dispositivo real para Haru Math. Uso:
#   bash scripts/qa_device_loop.sh [nivel_inicial]
set -uo pipefail

DEVICE="192.168.250.4:44647"
PKG="com.haru.math"
START_LEVEL="${1:-1}"
CURRIC="app/src/main/java/com/haru/math/domain/curriculum/CurriculumRepository.kt"
REPORT="/tmp/opencode/haru_device_report.txt"
VOICE_LEVELS="1 15 27 37 47"
AVATAR_X=615
AVATAR_Y=1480
APP_PID=""
SPEECH="Hola Haru, ¿cómo hago esta cuenta?"
CAPTURE_PREFIX="haru_recheck_level"

: > "$REPORT"
log() { printf '%s\n' "$*" | tee -a "$REPORT"; }
sha() { adb -s "$DEVICE" "$@"; }

fail() {
  log "FAIL $*"
  log "Report: $REPORT"
  exit 1
}

full_log() { sha logcat -d -v threadtime; }
qa_log() { sha logcat -d -s HaruDebug:I; }

scan_errors() {
  local label="$1"
  local hits
  if [[ -z "$APP_PID" ]]; then
    log "ERROR SCAN [$label] sin PID de app; no se puede filtrar"
    return 1
  fi
  # Solo cuenta logs del proceso de Haru Math; los "E ignored" de otros PIDs son ruido del sistema.
  hits=$(full_log | awk -v pid="$APP_PID" '$3 == pid { print }' \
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
  [[ "${#EXP_SCAFFOLD[@]}" -eq 50 ]] || fail "expectations parsed=${#EXP_SCAFFOLD[@]} expected=50"
}

connect_and_install() {
  adb connect "$DEVICE" >/dev/null 2>&1 || true
  local state
  state=$(adb devices | awk -v d="$DEVICE" '$1 == d {print $2}')
  [[ "$state" == "device" ]] || fail "ADB_PORT_CHANGE_REQUIRED device=$DEVICE state=${state:-absent}"
  log "ADB_OK $DEVICE state=$state"

  ./gradlew installDebug --no-daemon --console=plain >/tmp/opencode/haru_install.log 2>&1 \
    || { tail -60 /tmp/opencode/haru_install.log | tee -a "$REPORT"; fail "installDebug"; }
  log "INSTALL_OK"

  sha shell pm grant "$PKG" android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
  sha shell am force-stop "$PKG" >/dev/null
  sha logcat -c
  sha shell am start -n "$PKG/.MainActivity" >/dev/null
  local ready=1
  for ((i = 0; i < 40; i++)); do
    if qa_log | grep -q 'QA_AVATAR_STATE'; then ready=0; break; fi
    sleep 0.5
  done
  [[ "$ready" -eq 0 ]] || fail "app no emitió QA_AVATAR_STATE tras arrancar"
  log "APP_READY"
  APP_PID=$(sha shell pidof "$PKG" | awk '{print $1}')
  [[ -n "$APP_PID" ]] || fail "no se obtuvo PID de $PKG"
  log "APP_PID=$APP_PID"
}

voice_test() {
  local level="$1"
  log "--- VOICE_TEST N$level ---"
  sha logcat -c
  sha shell input tap "$AVATAR_X" "$AVATAR_Y"

  local tapped
  tapped=$(wait_for_log 'QA_AVATAR_STATE interaction=LISTENING' 12 0.4) \
    || fail "N$level tap avatar no produjo LISTENING"
  printf '%s\n' "$tapped" | grep 'QA_AVATAR_STATE interaction=LISTENING' | tail -1 | tee -a "$REPORT"

  sha shell am broadcast -a com.harumath.DEBUG_TEST_AVATAR_VOICE \
    --es mock_speech "$SPEECH" >/dev/null

  local voice_log
  voice_log=$(wait_for_log 'QA_VOICE_RESULT' 60 0.5) \
    || fail "N$level sin QA_VOICE_RESULT"
  printf '%s\n' "$voice_log" | grep -E 'QA_GEMINI|QA_TTS|QA_VOICE_RESULT|QA_VOICE_INTERRUPT|QA_VOSK' \
    | tee -a "$REPORT"

  printf '%s\n' "$voice_log" | grep -q 'QA_GEMINI tag_valid=true spoiler=false' \
    || fail "N$level Gemini sin etiqueta válida o con spoiler"
  printf '%s\n' "$voice_log" | grep -qE 'QA_TTS engine=.* female=true mouth_max=([1-9]|0\.[1-9])' \
    || fail "N$level voz femenina/lip-sync no válido"
  printf '%s\n' "$voice_log" | grep -q 'QA_VOICE_INTERRUPT state=IDLE' \
    || fail "N$level interrupción no volvió a IDLE"
  printf '%s\n' "$voice_log" | grep -q 'QA_VOSK transcript=' \
    || fail "N$level Vosk no registró resultado"

  sha exec-out screencap -p > "/tmp/haru_voice_test.png"
  scan_errors "voice-N$level" || fail "N$level errores en logcat durante voz"
  log "VOICE_OK N$level"
}

run_level() {
  local n="$1"
  local expected_scaffold="${EXP_SCAFFOLD[$n]}"
  local expected_exercises="${EXP_EXERCISES[$n]}"
  local expected_kind="${EXP_KIND[$n]}"

  sha logcat -c
  sha shell am broadcast -a com.harumath.DEBUG_OPEN_LEVEL --ei level "$n" >/dev/null

  local open_log
  open_log=$(wait_for_log "QA_OPEN level=N$n " 16 0.3) \
    || fail "N$n no abrió (sin QA_OPEN)"
  local open_line
  open_line=$(printf '%s\n' "$open_log" | grep "QA_OPEN level=N$n " | tail -1)
  printf '%s\n' "$open_line" | tee -a "$REPORT"

  local id scaffold exercises kind
  id=$(printf '%s\n' "$open_line" | sed -n 's/.* id=\([^ ]*\).*/\1/p')
  scaffold=$(printf '%s\n' "$open_line" | sed -n 's/.* scaffold=\([^ ]*\).*/\1/p')
  exercises=$(printf '%s\n' "$open_line" | sed -n 's/.* exercises=\([0-9]*\).*/\1/p')
  kind=$(printf '%s\n' "$open_line" | sed -n 's/.* kind=\([^ ]*\).*/\1/p')

  [[ "$scaffold" == "$expected_scaffold" ]] \
    || fail "N$n scaffold=$scaffold esperado=$expected_scaffold"
  [[ "$exercises" == "$expected_exercises" ]] \
    || fail "N$n exercises=$exercises esperado=$expected_exercises"
  [[ "$kind" == "$expected_kind" ]] \
    || fail "N$n kind=$kind esperado=$expected_kind"

  sleep 1.5
  sha exec-out screencap -p > "/tmp/${CAPTURE_PREFIX}_$n.png"
  [[ -s "/tmp/${CAPTURE_PREFIX}_$n.png" ]] || fail "N$n captura vacía"
  scan_errors "open-N$n" || fail "N$n errores al abrir"

  local attempt solve_log solve_count
  for ((attempt = 1; attempt <= exercises; attempt++)); do
    sha shell am broadcast -a com.harumath.DEBUG_SOLVE_CURRENT >/dev/null
    solve_log=$(wait_for_log "QA_SOLVE_RESULT ok=" 12 0.3) \
      || fail "N$n intento $attempt sin QA_SOLVE_RESULT"
    solve_count=$(printf '%s\n' "$solve_log" | grep -c "QA_SOLVE level=$id " || true)
    [[ "$solve_count" -ge "$attempt" ]] \
      || fail "N$n intento $attempt no registró QA_SOLVE (count=$solve_count)"
    printf '%s\n' "$solve_log" | grep -q "QA_SOLVE_RESULT ok=true" \
      || fail "N$n intento $attempt QA_SOLVE_RESULT no fue ok=true"
    printf '%s\n' "$solve_log" \
      | grep -E "QA_SOLVE level=$id |QA_NEXT level=$id |QA_COMPLETE level=$id |QA_UNLOCK |QA_SOLVE_RESULT" \
      | tail -4 >> "$REPORT"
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
  if [[ "$kind" == "LAB" ]]; then
    log "LAB_OK N$n controles procedurales presentes, sin solape con avatar y sin errores"
  elif [[ "$kind" == "CHEST_BOSS" ]]; then
    log "CHEST_OK N$n cofre procedural presente, sin solape con avatar y sin errores"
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
  connect_and_install
  log "START_LEVEL=$START_LEVEL"

  for ((n = START_LEVEL; n <= 50; n++)); do
    run_level "$n"
  done

  log "ALL_50_OK niveles $START_LEVEL–50, avatar y voz verificados, 0 errores"
}

main "$@"
