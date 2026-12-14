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
    reveal(head);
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

/**
 * Brings a day's header into view. Folded days are sticky and pile up near the
 * top (`.day-stack` in styles.css), so a folded day scrolled past sits in that
 * pile under the days after it, where scrollIntoView sees it as visible. Such a
 * day is scrolled to rest exactly at its sticky offset, where nothing covers it.
 */
function reveal(head: HTMLElement) {
  const day = head.closest<HTMLElement>('.day-stack > *');
  if (!day || getComputedStyle(day).position !== 'sticky') {
    head.scrollIntoView({ block: 'nearest' });
    return;
  }
  const stickAt = parseFloat(getComputedStyle(day).top) || 0;
  // Where the day would be without sticky positioning.
  day.style.position = 'static';
  const top = day.getBoundingClientRect().top;
  day.style.position = '';
  if (top < stickAt) window.scrollBy(0, top - stickAt);
  else head.scrollIntoView({ block: 'nearest' });
}
