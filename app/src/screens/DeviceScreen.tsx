import { StyleSheet, Text } from 'react-native';
import { colors } from '../theme';
import { Card, Screen } from '../ui';

export default function DeviceScreen() {
  return (
    <Screen title="Device" subtitle="The Bluetooth link to the ESP32.">
      <Card title="Not built yet">
        <Text style={styles.body}>
          Scanning, pairing and the live link arrive in Phase 4, once the parser and protocol are
          proven. Nothing to do here yet.
        </Text>
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: {
    color: colors.muted,
    fontSize: 14,
    lineHeight: 20,
  },
});
