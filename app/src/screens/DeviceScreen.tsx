import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import MapsNav, { LinkState, ScanResult, SetupState } from '../../modules/maps-nav/src/index';
import { colors, fontSize, radius, space } from '../theme';
import { Button, Card, Pill, Screen } from '../ui';

type Props = { state: SetupState | null; refresh: () => Promise<void> };

const LINK_LABELS: Record<LinkState, { label: string; tone: 'neutral' | 'good' | 'warn' }> = {
  disconnected: { label: 'Disconnected', tone: 'neutral' },
  scanning: { label: 'Scanning', tone: 'warn' },
  connecting: { label: 'Connecting', tone: 'warn' },
  connected: { label: 'Connected', tone: 'good' },
};

export default function DeviceScreen({ state, refresh }: Props) {
  const [devices, setDevices] = useState<ScanResult[]>([]);

  useEffect(() => {
    const subscription = MapsNav.addListener('onScanResult', (device) => {
      setDevices((previous) => mergeDevice(previous, device));
    });
    return () => subscription.remove();
  }, []);

  useEffect(() => {
    if (!state?.bluetoothPermission) return;
    MapsNav.startScan();
    return () => {
      MapsNav.stopScan();
    };
  }, [state?.bluetoothPermission]);

  useEffect(() => {
    if (state?.deviceAddress && state.linkState === 'disconnected') {
      MapsNav.selectDevice(state.deviceAddress);
    }
  }, [state?.deviceAddress]);

  async function connect(address: string) {
    await MapsNav.selectDevice(address);
    await refresh();
  }

  async function forget() {
    await MapsNav.forgetDevice();
    await refresh();
  }

  const link = LINK_LABELS[state?.linkState ?? 'disconnected'];

  if (!state?.bluetoothPermission) {
    return (
      <Screen title="Device" subtitle="Pair with the ESP32 on the handlebar.">
        <Card title="Permission needed">
          <Text style={styles.body}>
            Android requires explicit Bluetooth permission before the app can scan for the HUD.
          </Text>
          <Button
            label="Grant Bluetooth access"
            variant="primary"
            onPress={() => MapsNav.requestBluetoothPermissions()}
          />
        </Card>
      </Screen>
    );
  }

  return (
    <Screen title="Device" subtitle="Pair with the ESP32 on the handlebar." right={<Pill label={link.label} tone={link.tone} />}>
      <Card title="Saved HUD">
        {state?.deviceAddress ? (
          <>
            <View style={styles.savedRow}>
              <Text style={styles.deviceName}>{state.deviceName ?? 'ScootyHUD'}</Text>
              <Text style={styles.address}>{state.deviceAddress}</Text>
            </View>
            <View style={styles.actions}>
              <Button label="Forget" variant="danger" onPress={forget} />
            </View>
          </>
        ) : (
          <Text style={styles.body}>No HUD saved yet. Pick one below.</Text>
        )}
      </Card>

      <Card title="Available HUDs">
        {devices.length === 0 ? (
          <Text style={styles.body}>Scanning for a device advertising the ScootyHUD service…</Text>
        ) : (
          devices.map((device) => (
            <Pressable
              key={device.address}
              onPress={() => connect(device.address)}
              style={({ pressed }) => [styles.device, pressed && styles.devicePressed]}
            >
              <View style={styles.deviceText}>
                <Text style={styles.deviceName}>{device.name ?? 'Unnamed device'}</Text>
                <Text style={styles.address}>{device.address}</Text>
              </View>
              <Text style={styles.rssi}>{device.rssi} dBm</Text>
            </Pressable>
          ))
        )}
      </Card>
    </Screen>
  );
}

function mergeDevice(devices: ScanResult[], device: ScanResult): ScanResult[] {
  const others = devices.filter((item) => item.address !== device.address);
  return [...others, device].sort((left, right) => right.rssi - left.rssi).slice(0, 8);
}

const styles = StyleSheet.create({
  body: {
    color: colors.textMuted,
    fontSize: fontSize.small,
    lineHeight: 19,
  },
  savedRow: {
    gap: 2,
  },
  actions: {
    flexDirection: 'row',
    gap: space.sm,
  },
  device: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: space.md,
    paddingVertical: space.sm,
    paddingHorizontal: space.md,
    borderRadius: radius.md,
    backgroundColor: colors.surfaceRaised,
  },
  devicePressed: {
    opacity: 0.7,
  },
  deviceText: {
    flex: 1,
    gap: 2,
  },
  deviceName: {
    color: colors.text,
    fontSize: fontSize.body,
    fontWeight: '600',
  },
  address: {
    color: colors.textFaint,
    fontSize: fontSize.label,
  },
  rssi: {
    color: colors.textMuted,
    fontSize: fontSize.label,
    fontWeight: '600',
  },
});
