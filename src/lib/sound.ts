// The tone that ends a rest. Browsers only let a page make sound after the
// user has touched it, so the audio output is prepared when a timer starts
// (always inside a tap or key press) and used when it runs out.

let context: AudioContext | null = null;

/** Call from a user gesture. Safe to call repeatedly. */
export function primeSound(): void {
  try {
    context ??= new AudioContext();
    if (context.state === 'suspended') void context.resume().catch(() => undefined);
  } catch {
    context = null;
  }
}

/** Two short rising tones. Does nothing when sound is not available. */
export function playRestOver(): void {
  const ctx = context;
  if (!ctx || ctx.state !== 'running') return;
  try {
    const tones: [number, number][] = [
      [784, 0],
      [1047, 0.2],
    ];
    for (const [frequency, delay] of tones) {
      const start = ctx.currentTime + delay;
      const oscillator = ctx.createOscillator();
      const gain = ctx.createGain();
      oscillator.type = 'sine';
      oscillator.frequency.value = frequency;
      gain.gain.setValueAtTime(0.0001, start);
      gain.gain.exponentialRampToValueAtTime(0.3, start + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.0001, start + 0.18);
      oscillator.connect(gain).connect(ctx.destination);
      oscillator.start(start);
      oscillator.stop(start + 0.2);
    }
  } catch {
    /* sound is a bonus, never an error */
  }
}
