import { createContext, useCallback, useContext, useEffect, useRef, type ReactNode } from 'react';
import { Icon } from './Icon';

/** Longest time to wait for the closing animation before removing the sheet anyway. */
const EXIT_TIMEOUT_MS = 400;

type Dismiss = (then?: () => void) => void;
const SheetContext = createContext<Dismiss | null>(null);

/**
 * Closes the surrounding sheet with its exit animation. Pass a callback to run
 * something else once it is gone instead of the sheet's own onClose.
 */
export function useSheetDismiss(): Dismiss {
  const dismiss = useContext(SheetContext);
  if (!dismiss) throw new Error('useSheetDismiss must be used inside a Sheet');
  return dismiss;
}

interface SheetProps {
  title: string;
  onClose: () => void;
  children: ReactNode;
}

/** A modal that slides up from the bottom edge, within thumb reach. */
export function Sheet({ title, onClose, children }: SheetProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const closing = useRef(false);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    // closedby="any" lets the browser close the sheet on a tap outside, Esc and
    // the phone's back gesture. React does not know the attribute yet.
    dialog.setAttribute('closedby', 'any');
    if (!dialog.open) dialog.showModal();
    return () => dialog.close();
  }, []);

  // The sheet is removed from the page by its parent, which would skip any exit
  // transition. So play the exit first (the stylesheet keys it off data-closing),
  // then hand over.
  const dismiss = useCallback<Dismiss>(
    (then) => {
      const dialog = ref.current;
      const done = then ?? onClose;
      if (!dialog || closing.current) return;
      closing.current = true;
      dialog.setAttribute('data-closing', '');
      const animations = dialog.getAnimations({ subtree: true });
      const settled = Promise.allSettled(animations.map((a) => a.finished));
      const timeout = new Promise((resolve) => setTimeout(resolve, EXIT_TIMEOUT_MS));
      void Promise.race([settled, timeout]).then(done);
    },
    [onClose],
  );

  return (
    <dialog
      ref={ref}
      className="sheet"
      aria-label={title}
      onCancel={(e) => {
        // Esc, back gesture or a tap outside: close with the animation instead of instantly.
        e.preventDefault();
        dismiss();
      }}
      onClick={(e) => {
        // Tap-outside fallback for browsers without closedby (Safari).
        if ('closedBy' in HTMLDialogElement.prototype || e.target !== ref.current) return;
        const rect = ref.current.getBoundingClientRect();
        const inside =
          e.clientY >= rect.top && e.clientY <= rect.bottom && e.clientX >= rect.left && e.clientX <= rect.right;
        if (!inside) dismiss();
      }}
    >
      <SheetContext.Provider value={dismiss}>
        <div className="sheet-body">
          <div className="sheet-head">
            <h2>{title}</h2>
            <button type="button" className="icon-btn" onClick={() => dismiss()} aria-label="Close">
              <Icon name="close" />
            </button>
          </div>
          {children}
        </div>
      </SheetContext.Provider>
    </dialog>
  );
}

interface ConfirmProps {
  title: string;
  message: ReactNode;
  confirmLabel: string;
  onConfirm: () => void;
  onClose: () => void;
  children?: ReactNode;
}

function ConfirmActions({ confirmLabel, onConfirm }: Pick<ConfirmProps, 'confirmLabel' | 'onConfirm'>) {
  const dismiss = useSheetDismiss();
  return (
    <div className="sheet-actions">
      <button type="button" className="btn btn-danger" onClick={() => dismiss(onConfirm)}>
        {confirmLabel}
      </button>
      <button type="button" className="btn" onClick={() => dismiss()}>
        Cancel
      </button>
    </div>
  );
}

export function ConfirmSheet({ title, message, confirmLabel, onConfirm, onClose, children }: ConfirmProps) {
  return (
    <Sheet title={title} onClose={onClose}>
      <p className="sheet-text">{message}</p>
      {children}
      <ConfirmActions confirmLabel={confirmLabel} onConfirm={onConfirm} />
    </Sheet>
  );
}
