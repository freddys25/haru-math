# Haru 2.5D - Demo Web (rehecho)

Demo controlable por IA basado en:
- `../profesora_apose_base.png` (base de apariencia)
- `../piezas_rig/*.png` (piezas nombradas)
- `../piezas_rig/offsets.json` (posiciones en canvas 896x1200)

No es Live2D `.moc3`.

## Ejecutar

Servidor iniciado desde la raíz de `haru avatar`:

```bash
cd "/home/savierjbeli/Documentos/profe haru/haru avatar"
python3 -m http.server 8081
```

Abrir: http://127.0.0.1:8081/demo_web/

## API IA

```js
haru.set({
  mouthOpen: 0.8,
  blink: 0,
  headYaw: 10,
  headPitch: -2,
  headRoll: 0,
  armRaise: 0.4
});
haru.getState();
```

## Notas

- El posicionamiento de piezas viene de `offsets.json` (auto/heurístico en rasgos faciales); puede requerir ajuste fino.
- Para compatibilidad Live2D real se necesita rig y exportación en Live2D Cubism Editor.
