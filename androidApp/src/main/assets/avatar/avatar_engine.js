/*
 * Haru Math — contrato del motor de avatar opcional (Live2D Cubism / Spine).
 *
 * La app funciona sin este archivo: Bitmap+Canvas procedural es la ruta por defecto.
 * Si el usuario aporta un modelo en assets/avatar/ (model3.json + texturas) y un
 * adaptador WebView, este bridge recibe los mismos parámetros que AvatarEngine.kt.
 *
 * Nativo -> JS: window.HaruAvatarBridge.apply(frame)
 * JS -> nativo: window.HaruAvatarBridge.postMessage({ type: 'ready' })
 */

(function (global) {
  'use strict';

  var PARAM = {
    BREATH: 'ParamBreath',
    EYE_X: 'ParamEyeBallX',
    EYE_Y: 'ParamEyeBallY',
    MOUTH: 'ParamMouthOpenY',
    MOUTH_FORM: 'ParamMouthForm',
    BODY_X: 'ParamBodyAngleX',
    HEAD_Y: 'ParamAngleY'
  };

  var EMOTIONS = ['euforia', 'animo_curioso', 'empatia_suave', 'explicando', 'celebracion_nivel'];
  var state = {
    breath: 0, eyeX: 0, eyeY: 0, mouthOpen: 0, mouthForm: 0,
    sway: 0, headTilt: 0, blink: 0, emotion: 'explicando',
    modelPath: null, modelLoaded: false,
    pointerX: 0, pointerY: 0, lastNativeFrame: 0
  };

  var listeners = [];
  var liveModel = null;
  var idleHandle = null;
  var idleClock = 0;
  var lastIdleAt = 0;
  var nextBlinkAt = 3200;

  function clamp(value, min, max) {
    return Math.max(min, Math.min(max, value));
  }

  function setParameter(name, value) {
    if (name === PARAM.BREATH) state.breath = clamp(value, -1, 1);
    if (name === PARAM.EYE_X) state.eyeX = clamp(value, -1, 1);
    if (name === PARAM.EYE_Y) state.eyeY = clamp(value, -1, 1);
    if (name === PARAM.MOUTH) state.mouthOpen = clamp(value, 0, 1);
    if (name === PARAM.MOUTH_FORM) state.mouthForm = clamp(value, -1, 1);
    if (name === PARAM.BODY_X) state.sway = clamp(value, -1, 1);
    if (name === PARAM.HEAD_Y) state.headTilt = clamp(value, -1, 1);
    notify(name, value);
  }

  function setEmotion(emotion) {
    if (EMOTIONS.indexOf(emotion) >= 0) state.emotion = emotion;
    notify('emotion', emotion);
  }

  function setMouthAmplitude(amplitude) {
    setParameter(PARAM.MOUTH, amplitude);
    setParameter(PARAM.MOUTH_FORM, 0.35 + amplitude * 0.65);
  }

  function setEyeTarget(x, y) {
    state.pointerX = clamp(x, -1, 1);
    state.pointerY = clamp(y, -1, 1);
    setParameter(PARAM.EYE_X, x);
    setParameter(PARAM.EYE_Y, y);
  }

  function apply(frame) {
    if (!frame) return;
    state.lastNativeFrame = Date.now();
    if (typeof frame.eyeX === 'number') state.pointerX = frame.eyeX;
    if (typeof frame.eyeY === 'number') state.pointerY = frame.eyeY;
    setParameter(PARAM.BREATH, frame.breath || 0);
    setParameter(PARAM.EYE_X, frame.eyeX || 0);
    setParameter(PARAM.EYE_Y, frame.eyeY || 0);
    setParameter(PARAM.MOUTH, frame.mouthOpen || 0);
    setParameter(PARAM.MOUTH_FORM, typeof frame.mouthForm === 'number'
      ? frame.mouthForm
      : 0.35 + (frame.mouthOpen || 0) * 0.65);
    setParameter(PARAM.BODY_X, frame.sway || 0);
    setParameter(PARAM.HEAD_Y, frame.headTilt || 0);
    setEmotion(frame.emotion || 'explicando');
    pushToModel();
  }

  function runtimeClass() {
    if (global.PIXI && global.PIXI.live2d && global.PIXI.live2d.Live2DModel) {
      return global.PIXI.live2d.Live2DModel;
    }
    if (global.Live2DModel) return global.Live2DModel;
    return null;
  }

  function pushToModel() {
    if (!liveModel || !liveModel.internalModel) return;
    var parameters = liveModel.internalModel.parameters || [];
    function applyParam(name, value) {
      for (var i = 0; i < parameters.length; i += 1) {
        var id = parameters[i].id || parameters[i].name || '';
        if (id.indexOf(name) >= 0 && parameters[i].setValue) {
          parameters[i].setValue(value);
          return;
        }
      }
    }
    applyParam('ParamBreath', state.breath);
    applyParam('ParamEyeBallX', state.eyeX);
    applyParam('ParamEyeBallY', state.eyeY);
    applyParam('ParamMouthOpenY', state.mouthOpen);
    applyParam('ParamMouthForm', state.mouthForm);
    applyParam('ParamBodyAngleX', state.sway);
    applyParam('ParamAngleY', state.headTilt);
    if (liveModel.internalModel.motionManager && liveModel.internalModel.motionManager.setExpression) {
      liveModel.internalModel.motionManager.setExpression(state.emotion);
    }
  }

  function loadModel(path) {
    if (!path) return Promise.reject(new Error('Sin ruta de modelo'));
    var RuntimeModel = runtimeClass();
    if (!RuntimeModel) {
      notify('modelLoadFailed', path);
      return Promise.reject(new Error('Runtime Live2D no disponible'));
    }
    return Promise.resolve(RuntimeModel.from ? RuntimeModel.from(path) : new RuntimeModel(path))
      .then(function (model) {
        liveModel = model;
        state.modelPath = path;
        state.modelLoaded = true;
        startIdleLoop();
        notify('modelLoaded', path);
        return model;
      })
      .catch(function (error) {
        liveModel = null;
        state.modelLoaded = false;
        stopIdleLoop();
        notify('modelLoadFailed', path);
        throw error;
      });
  }

  /** El nativo inyecta la lista de rutas encontradas en assets/avatar/. */
  function detectModel(candidates) {
    var list = Array.isArray(candidates) ? candidates : (global.HaruModelCandidates || []);
    var found = list.filter(function (path) { return /\.model3\.json($|\?)/i.test(path); })[0];
    if (!found) {
      notify('modelLoadFailed', null);
      return Promise.reject(new Error('No hay .model3.json en assets/avatar/'));
    }
    return loadModel(found);
  }

  /**
   * Bucle vivo a 60 FPS para el modelo Live2D. El nativo sigue enviando frames
   * desde AvatarEngine.kt; este bucle solo toma el relevo cuando el nativo calla,
   * de modo que nunca se pelean por los mismos parámetros.
   */
  function idleStep(delta) {
    idleClock += delta;
    var breath = Math.sin((idleClock / 2200) * Math.PI * 2);
    var sway = Math.sin((idleClock / 4100) * Math.PI * 2) * 0.6;
    var blink = 0;
    if (idleClock >= nextBlinkAt) {
      var blinkPhase = idleClock - nextBlinkAt;
      if (blinkPhase < 120) {
        blink = Math.sin((blinkPhase / 120) * Math.PI);
      } else {
        blink = 0;
        nextBlinkAt = idleClock + 2600 + Math.random() * 1600;
      }
    }
    var emotionBias = state.emotion === 'celebracion_nivel' ? 0.18
      : state.emotion === 'euforia' ? 0.10
      : state.emotion === 'empatia_suave' ? -0.07
      : 0.02;

    state.breath = breath;
    state.sway = sway;
    state.blink = blink;
    state.headTilt = emotionBias + sway * 0.6;
    state.eyeX += (state.pointerX - state.eyeX) * Math.min(1, delta / 110);
    state.eyeY += (state.pointerY - state.eyeY) * Math.min(1, delta / 110);
    pushToModel();
  }

  function idleTick(now) {
    var delta = lastIdleAt === 0 ? 16 : now - lastIdleAt;
    lastIdleAt = now;
    if (state.modelLoaded && Date.now() - state.lastNativeFrame > 120) {
      idleStep(Math.min(delta, 64));
    }
    idleHandle = global.requestAnimationFrame(idleTick);
  }

  function startIdleLoop() {
    if (idleHandle === null && typeof global.requestAnimationFrame === 'function') {
      lastIdleAt = 0;
      nextBlinkAt = idleClock + 2600 + Math.random() * 1200;
      idleHandle = global.requestAnimationFrame(idleTick);
    }
  }

  function stopIdleLoop() {
    if (idleHandle !== null && typeof global.cancelAnimationFrame === 'function') {
      global.cancelAnimationFrame(idleHandle);
    }
    idleHandle = null;
  }

  function notify(name, value) {
    listeners.forEach(function (listener) { listener(name, value); });
  }

  function onParameterChange(listener) {
    if (typeof listener === 'function') listeners.push(listener);
  }

  global.HaruAvatarBridge = {
    PARAM: PARAM,
    state: state,
    setParameter: setParameter,
    setEmotion: setEmotion,
    setMouthAmplitude: setMouthAmplitude,
    setEyeTarget: setEyeTarget,
    apply: apply,
    loadModel: loadModel,
    detectModel: detectModel,
    startIdleLoop: startIdleLoop,
    stopIdleLoop: stopIdleLoop,
    runtimeClass: runtimeClass,
    onParameterChange: onParameterChange,
    postMessage: function (message) {
      if (global.Android && global.Android.postMessage) {
        global.Android.postMessage(JSON.stringify(message));
      }
    }
  };

  global.HaruAvatarBridge.postMessage({ type: 'ready', engine: 'idle-60fps' });
})(window);
