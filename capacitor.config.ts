const config = {
  appId: 'app.retrowave.player',
  appName: 'RETRO.WAVE',
  webDir: 'dist',
  bundledWebRuntime: false,
  backgroundColor: '#171817',
  android: {
    allowMixedContent: false,
    captureInput: true,
    webContentsDebuggingEnabled: false,
  },
  server: {
    androidScheme: 'https',
  },
  plugins: {
    SplashScreen: {
      launchShowDuration: 1200,
      backgroundColor: '#171817',
      showSpinner: false,
    },
    StatusBar: {
      backgroundColor: '#171817',
      style: 'DARK',
    },
  },
};

export default config;
