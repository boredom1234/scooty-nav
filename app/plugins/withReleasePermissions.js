const { withDangerousMod } = require('expo/config-plugins');
const fs = require('fs');
const path = require('path');

const REMOVED_PERMISSIONS = [
  'android.permission.INTERNET',
  'android.permission.SYSTEM_ALERT_WINDOW',
  'android.permission.VIBRATE',
  'android.permission.READ_EXTERNAL_STORAGE',
  'android.permission.WRITE_EXTERNAL_STORAGE',
];

const RELEASE_MANIFEST = `<manifest xmlns:android="http://schemas.android.com/apk/res/android" xmlns:tools="http://schemas.android.com/tools">
${REMOVED_PERMISSIONS.map((name) => `  <uses-permission android:name="${name}" tools:node="remove" />`).join('\n')}
</manifest>
`;

module.exports = function withReleasePermissions(config) {
  return withDangerousMod(config, [
    'android',
    async (modConfig) => {
      const target = path.join(
        modConfig.modRequest.platformProjectRoot,
        'app',
        'src',
        'release',
        'AndroidManifest.xml'
      );
      fs.mkdirSync(path.dirname(target), { recursive: true });
      fs.writeFileSync(target, RELEASE_MANIFEST);
      return modConfig;
    },
  ]);
};
