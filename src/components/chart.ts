import { useEffect, useRef, useState, type RefObject } from 'react';

/** Round tick values covering [min, max] with roughly `count` steps. */
export function niceTicks(min: number, max: number, count = 4): number[] {
  if (!(max > min)) {
    const pad = Math.abs(min) > 0 ? Math.abs(min) * 0.05 : 1;
    min -= pad;
    max += pad;
  }
  const rough = (max - min) / count;
  const pow = 10 ** Math.floor(Math.log10(rough));
  const unit = rough / pow;
  const step = (unit >= 5 ? 10 : unit >= 2 ? 5 : unit >= 1 ? 2 : 1) * pow;
  const start = Math.floor(min / step + 1e-9) * step;
  const end = Math.ceil(max / step - 1e-9) * step;
  const ticks: number[] = [];
  for (let v = start; v <= end + step / 2; v += step) ticks.push(Math.round(v * 1e6) / 1e6);
  return ticks;
}

/** Tracks the rendered width of an element so the SVG can be drawn at 1:1. */
export function useWidth<T extends HTMLElement>(): [RefObject<T | null>, number] {
  const ref = useRef<T>(null);
  const [width, setWidth] = useState(0);
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    setWidth(el.clientWidth);
    const observer = new ResizeObserver(() => setWidth(el.clientWidth));
    observer.observe(el);
    return () => observer.disconnect();
  }, []);
  return [ref, width];
}

/**
 * Shared scrubbing behaviour: drag or hover to pick the nearest data position,
 * arrow keys to step. The selection clears when the pointer leaves (mouse) or
 * when something outside the chart is touched.
 */
export function useScrub(count: number, indexAt: (clientX: number) => number) {
  const [active, setActive] = useState<number | null>(null);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (active === null) return;
    const clear = (e: PointerEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setActive(null);
    };
    document.addEventListener('pointerdown', clear);
    return () => document.removeEventListener('pointerdown', clear);
  }, [active]);

  const handlers = {
    onPointerDown: (e: React.PointerEvent) => setActive(indexAt(e.clientX)),
    onPointerMove: (e: React.PointerEvent) => {
      if (e.pointerType === 'mouse' || e.buttons > 0 || e.pointerType === 'touch') setActive(indexAt(e.clientX));
    },
    onPointerLeave: (e: React.PointerEvent) => {
      if (e.pointerType === 'mouse') setActive(null);
    },
    onBlur: () => setActive(null),
    onKeyDown: (e: React.KeyboardEvent) => {
      if (count === 0) return;
      const from = active ?? count - 1;
      if (e.key === 'ArrowLeft') setActive(Math.max(0, active === null ? count - 1 : from - 1));
      else if (e.key === 'ArrowRight') setActive(Math.min(count - 1, active === null ? count - 1 : from + 1));
      else if (e.key === 'Escape') setActive(null);
      else return;
      e.preventDefault();
    },
  };
  return { active, ref, handlers };
}
