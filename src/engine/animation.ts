import { EasingType, Keyframe, ScreenElement } from '../types/dialer';

export interface InterpolatedTransform {
  x: number;
  y: number;
  scale: number;
  rotation: number;
  opacity: number;
  color?: string;
}

export function applyEasing(t: number, easing: EasingType): number {
  const clamped = Math.max(0, Math.min(1, t));
  switch (easing) {
    case 'linear':
      return clamped;
    case 'ease-out':
      return 1 - Math.pow(1 - clamped, 3);
    case 'ease-in-out':
      return clamped < 0.5
        ? 4 * clamped * clamped * clamped
        : 1 - Math.pow(-2 * clamped + 2, 3) / 2;
    case 'spring': {
      // Critically/under-damped spring settle curve (low overshoot for Realme 8 5G feel)
      const c4 = (2 * Math.PI) / 3.2;
      if (clamped === 0) return 0;
      if (clamped === 1) return 1;
      return Math.pow(2, -9.2 * clamped) * Math.sin((clamped * 10 - 0.75) * c4) + 1;
    }
    default:
      return clamped;
  }
}

export function evaluateElementTransform(
  element: ScreenElement,
  timeSec: number,
  animateEnabled = true
): InterpolatedTransform {
  if (!animateEnabled || !element.keyframes || element.keyframes.length === 0) {
    return { x: 0, y: 0, scale: 1, rotation: 0, opacity: 1 };
  }

  const sorted = [...element.keyframes].sort((a, b) => a.time - b.time);

  if (timeSec <= sorted[0].time) {
    return {
      x: sorted[0].x,
      y: sorted[0].y,
      scale: sorted[0].scale,
      rotation: sorted[0].rotation,
      opacity: sorted[0].opacity,
      color: sorted[0].color,
    };
  }

  const last = sorted[sorted.length - 1];
  if (timeSec >= last.time) {
    return {
      x: last.x,
      y: last.y,
      scale: last.scale,
      rotation: last.rotation,
      opacity: last.opacity,
      color: last.color,
    };
  }

  let prev: Keyframe = sorted[0];
  let next: Keyframe = last;
  for (let i = 0; i < sorted.length - 1; i++) {
    if (timeSec >= sorted[i].time && timeSec <= sorted[i + 1].time) {
      prev = sorted[i];
      next = sorted[i + 1];
      break;
    }
  }

  const span = next.time - prev.time;
  const rawT = span > 0.0001 ? (timeSec - prev.time) / span : 1;
  const p = applyEasing(rawT, next.easing);

  return {
    x: prev.x + (next.x - prev.x) * p,
    y: prev.y + (next.y - prev.y) * p,
    scale: prev.scale + (next.scale - prev.scale) * p,
    rotation: prev.rotation + (next.rotation - prev.rotation) * p,
    opacity: Math.max(0, Math.min(1, prev.opacity + (next.opacity - prev.opacity) * p)),
    color: p < 0.5 ? prev.color : next.color ?? prev.color,
  };
}
