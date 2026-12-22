import { DialerConfig, SimPolicy } from '../types/dialer';

export function downloadJsonFile(filename: string, data: unknown): void {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function generateAndroidBlueprint(config: DialerConfig, simPolicy: SimPolicy): {
  filename: string;
  content: string;
} {
  const yaml = `name: Build Dialer 2.0 APK

on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build-debug-apk:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout DIALER-2.0
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
          cache: 'gradle'

      - name: Setup Android SDK
        uses: android-actions/setup-android@v3

      - name: Run Unit Tests & Lint
        run: ./gradlew testDebugUnitTest lintDebug

      - name: Assemble Debug APK
        run: ./gradlew assembleDebug

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: dialer-2.0-debug-apk
          path: app/build/outputs/apk/debug/app-debug.apk
`;

  const bundle = {
    repository: 'https://github.com/yasar-7/DIALER-2.0',
    targetDevice: 'Realme 8 5G (RMX3241) · Android 13 · Dimensity 700 · 4 GB RAM',
    uiReference: 'https://github.com/yazzr-user/UI-command- (Liquid Glass AI Studio Pack)',
    centralSimPolicy: simPolicy,
    exportedAt: new Date().toISOString(),
    config,
    androidFiles: {
      '.github/workflows/build-apk.yml': yaml,
      'CentralSimRouter.kt': `package com.dialer2.telecom\n\nimport android.telecom.PhoneAccountHandle\n\n// Single source of truth for outgoing call routing (policy=${simPolicy})\n// Blocks silent SIM 1 fallback and ignores incoming SIM metadata on callback.\nobject CentralSimRouter {\n    fun resolve(configuredSimId: String, availableHandles: Map<String, PhoneAccountHandle>, isEmergency: Boolean): PhoneAccountHandle? {\n        if (isEmergency) return null // Handled by Android emergency routing\n        return availableHandles[configuredSimId]\n            ?: error("Configured SIM $configuredSimId is unavailable — silent fallback blocked.")\n    }\n}`,
    },
  };

  return {
    filename: 'dialer-2.0-android-blueprint.json',
    content: JSON.stringify(bundle, null, 2),
  };
}
