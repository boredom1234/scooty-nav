const { withDangerousMod } = require('expo/config-plugins');
const fs = require('fs');
const path = require('path');

const KEYSTORE_FILE = 'scootynav.keystore';

module.exports = function withSigning(config) {
  return withDangerousMod(config, [
    'android',
    async (modConfig) => {
      const source = path.join(modConfig.modRequest.projectRoot, 'credentials', KEYSTORE_FILE);
      if (!fs.existsSync(source)) {
        throw new Error(`${KEYSTORE_FILE} missing from credentials/. See README.md.`);
      }

      const target = path.join(modConfig.modRequest.platformProjectRoot, 'app', 'debug.keystore');
      fs.copyFileSync(source, target);
      return modConfig;
    },
  ]);
};
