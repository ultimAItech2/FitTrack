import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'io.github.ultimaitech2.fittrack',
  appName: 'FitTrack',
  webDir: 'dist',
  backgroundColor: '#1f2937',
  plugins: {
    SystemBars: {
      // The page already pads itself with env(safe-area-inset-*).
      insetsHandling: 'css',
      initialViewportFitValueHint: 'cover',
    },
  },
};

export default config;
