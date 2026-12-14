import { useEffect, useRef, useState } from 'react';
import { Alert, StyleSheet, Switch, Text, View } from 'react-native';
import MapsNav, { ScanResult, SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Button, Card, Pill, Row } from '../ui';

type Props = { state: SetupState; refresh: () => Promise<void> };
type ScanPhase = 'idle' | 'scanning' | 'empty';

const SCAN_DURATION_MS = 10_000;

export function ConnectCard({ state, refresh }: Props) {
  const [devices, setDevices] = useState<ScanResult[]>([]);
  const [phase, setPhase] = useState<ScanPhase>('idle');
  const [error, setError] = useState<string | null>(null);
  const devicesRef = useRef<ScanResult[]>([]);
  const scanTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const ready = state.bluetoothPermission && state.bluetoothEnabled;
  const blocked =
    !state.notificationAccess || !state.bluetoothPermission || !state.batteryUnrestricted;
  const actionVariant = blocked ? 'secondary' : 'primary';

  useEffect(() => {
    const deviceSubscription = MapsNav.addListener('onScanResult', (device) => {
      remember(mergeDevice(devicesRef.current, device));
    });
    const errorSubscription = MapsNav.addListener('onError', (event) => setError(event.message));
    return () => {
      deviceSubscription.remove();
      errorSubscription.remove();
    };
  }, []);

  useEffect(() => {
    if (state.deviceAddress && state.linkState === 'disconnected') {
      MapsNav.selectDevice(state.deviceAddress);
    }
  }, [state.deviceAddress]);

  useEffect(() => {
    if (state.linkState === 'connected') setError(null);
  }, [state.linkState]);

  useEffect(() => {
    if (!ready || state.deviceAddress || state.linkState === 'connected') return;
    startScan();
    return () => stopScan();
  }, [ready, state.deviceAddress, state.linkState]);

  useEffect(() => () => clearScanTimer(), []);

  function remember(next: ScanResult[]) {
    devicesRef.current = next;
    setDevices(next);
  }

  function clearScanTimer() {
    if (scanTimer.current) {
      clearTimeout(scanTimer.current);
      scanTimer.current = null;
    }
  }

  function stopScan() {
    clearScanTimer();
    MapsNav.stopScan();
  }

  function startScan() {
    setError(null);
    remember([]);
    setPhase('scanning');
    MapsNav.startScan();
    clearScanTimer();
    scanTimer.current = setTimeout(() => {
      MapsNav.stopScan();
      setPhase(devicesRef.current.length > 0 ? 'idle' : 'empty');
    }, SCAN_DURATION_MS);
  }

  async function connect(address: string) {
    await MapsNav.selectDevice(address);
    await refresh();
  }

  async function toggleFlipped(flipped: boolean) {
    await MapsNav.setDisplayFlipped(flipped);
    await refresh();
  }

  async function toggleTheme(light: boolean) {
    await MapsNav.setLightTheme(light);
    await refresh();
  }

  function confirmForget() {
    Alert.alert('Forget this HUD?', 'You will need to scan and connect again.', [
      { text: 'Cancel', style: 'cancel' },
      {
        text: 'Forget',
        style: 'destructive',
        onPress: async () => {
          await MapsNav.forgetDevice();
          await refresh();
        },
      },
    ]);
  }

  return (
    <Card title="Display">
      {error ? (
        <Text style={styles.error} accessibilityLiveRegion="polite">
          {error}
        </Text>
      ) : null}

      {!state.bluetoothPermission ? (
        <View style={styles.block}>
          <Text style={styles.title}>Bluetooth permission needed</Text>
          <Text style={styles.body}>Android requires permission before the app can scan.</Text>
          <Button
            label="Allow Bluetooth access"
            variant={actionVariant}
            onPress={() => MapsNav.requestBluetoothPermissions()}
          />
        </View>
      ) : !state.bluetoothEnabled ? (
        <View style={styles.block}>
          <Text style={styles.title}>Bluetooth is off</Text>
          <Text style={styles.body}>Turn Bluetooth on, then connect the display.</Text>
          <Button
            label="Open Bluetooth settings"
            variant={actionVariant}
            onPress={() => MapsNav.openBluetoothSettings()}
          />
        </View>
      ) : state.linkState === 'connected' ? (
        <View style={styles.block}>
          <View style={styles.connectedHeader}>
            <Text style={styles.title}>ScootyHUD</Text>
            <Pill label="Connected" tone="good" />
          </View>
          <Text style={styles.body}>{state.deviceAddress}</Text>
          <Button label="Forget this HUD" variant="danger" onPress={confirmForget} />
        </View>
      ) : (
        <View style={styles.block}>
          <View style={styles.connectedHeader}>
            <Text style={styles.title}>
              {state.deviceAddress ? 'Saved HUD disconnected' : 'No HUD saved'}
            </Text>
            <Pill
              label={state.linkState === 'connecting' ? 'Connecting' : 'Offline'}
              tone={state.linkState === 'connecting' ? 'warn' : 'neutral'}
            />
          </View>

          {phase === 'scanning' ? (
            <Text style={styles.body}>Looking for ScootyHUD…</Text>
          ) : phase === 'empty' ? (
            <Text style={styles.body}>No HUD found nearby.</Text>
          ) : null}

          <View style={styles.actions}>
            {state.deviceAddress ? (
              <Button
                label="Connect"
                variant={actionVariant}
                onPress={() => connect(state.deviceAddress as string)}
              />
            ) : (
              <Button label="Scan for HUDs" variant={actionVariant} onPress={startScan} />
            )}
            {state.deviceAddress ? <Button label="Scan again" onPress={startScan} /> : null}
          </View>

          {devices.length > 0 ? (
            <View style={styles.list}>
              {devices.map((device) => (
                <Row
                  key={device.address}
                  label={device.name ?? 'Unnamed device'}
                  value={`${device.rssi} dBm`}
                  onPress={() => connect(device.address)}
                />
              ))}
            </View>
          ) : null}
        </View>
      )}

      <ToggleRow label="Upside down" value={state.displayFlipped} onChange={toggleFlipped} />
      <ToggleRow label="Light display" value={state.lightTheme} onChange={toggleTheme} />
    </Card>
  );
}

type ToggleRowProps = {
  label: string;
  value: boolean;
  onChange: (next: boolean) => void;
};

function ToggleRow({ label, value, onChange }: ToggleRowProps) {
  return (
    <View style={styles.toggleRow}>
      <Text style={styles.toggleLabel}>{label}</Text>
      <Switch
        accessibilityLabel={label}
        value={value}
        onValueChange={onChange}
        trackColor={{ false: colors.line, true: colors.accent }}
        thumbColor={colors.ink}
      />
    </View>
  );
}

function mergeDevice(devices: ScanResult[], device: ScanResult): ScanResult[] {
  const others = devices.filter((item) => item.address !== device.address);
  return [...others, device].sort((left, right) => right.rssi - left.rssi).slice(0, 8);
}

const styles = StyleSheet.create({
  block: {
    gap: space.xs,
  },
  connectedHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.xs,
  },
  title: {
    flex: 1,
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
  },
  body: {
    color: colors.muted,
    ...type.body,
  },
  error: {
    color: colors.danger,
    ...type.body,
  },
  actions: {
    flexDirection: 'row',
    gap: space.xs,
    flexWrap: 'wrap',
  },
  list: {
    paddingTop: space.xxs,
  },
  toggleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.xs,
    minHeight: 44,
  },
  toggleLabel: {
    flex: 1,
    color: colors.ink,
    ...type.body,
  },
});
