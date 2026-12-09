import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * One folded-open day at a time, for the Plan and Log pages. Days start folded.
 * Opening a day brings its header into view (a day folding away above it would
 * otherwise push it off screen); saving folds it and puts focus back on the header.
 */
export function useOpenDay(initial: string | null = null) {
  const [openId, setOpenId] = useState<string | null>(initial);
  const heads = useRef(new Map<string, HTMLElement>());
  const pending = useRef<{ id: string; focus: boolean } | null>(initial ? { id: initial, focus: false } : null);

  useEffect(() => {
    const next = pending.current;
    if (!next) return;
    pending.current = null;
    const head = heads.current.get(next.id);
    if (!head) return;
    head.scrollIntoView({ block: 'nearest' });
    if (next.focus) head.focus({ preventScroll: true });
  }, [openId]);

  const toggle = useCallback((id: string) => {
    setOpenId((current) => {
      if (current === id) return null;
      pending.current = { id, focus: false };
      return id;
    });
  }, []);

  const save = useCallback((id: string) => {
    pending.current = { id, focus: true };
    setOpenId(null);
  }, []);

  /** Ref callback for the button that folds a day open and shut. */
  const headRef = useCallback(
    (id: string) => (el: HTMLElement | null) => {
      if (el) heads.current.set(id, el);
      else heads.current.delete(id);
    },
    [],
  );

  return { openId, toggle, save, headRef };
}
