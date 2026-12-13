import { useEffect, useRef, useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import MapsNav, { LinkState, ScanResult, SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Button, Card, Pill, Row, Screen, StateView } from '../ui';

type Props = { state: SetupState | null; refresh: () => Promise<void> };

type ScanPhase = 'idle' | 'scanning' | 'empty';

const SCAN_DURATION_MS = 10_000;

const LINK_LABELS: Record<LinkState, { label: string; tone: 'neutral' | 'good' | 'warn' }> = {
  disconnected: { label: 'Disconnected', tone: 'neutral' },
  scanning: { label: 'Scanning', tone: 'warn' },
  connecting: { label: 'Connecting', tone: 'warn' },
  connected: { label: 'Connected', tone: 'good' },
};

export default function DeviceScreen({ state, refresh }: Props) {
  const [devices, setDevices] = useState<ScanResult[]>([]);
  const [phase, setPhase] = useState<ScanPhase>('idle');
  const [error, setError] = useState<string | null>(null);
  const devicesRef = useRef<ScanResult[]>([]);
  const scanTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const ready = Boolean(state?.bluetoothPermission) && Boolean(state?.bluetoothEnabled);

  useEffect(() => {
    const deviceSubscription = MapsNav.addListener('onScanResult', (device) => {
      rememberDevice(mergeDevice(devicesRef.current, device));
    });
    const errorSubscription = MapsNav.addListener('onError', (event) => setError(event.message));
    return () => {
      deviceSubscription.remove();
      errorSubscription.remove();
    };
  }, []);

  useEffect(() => {
    if (!ready || state?.deviceAddress) return;
    startScan();
    return () => stopScan();
  }, [ready, state?.deviceAddress]);

  useEffect(() => {
    if (state?.deviceAddress && state.linkState === 'disconnected') {
      MapsNav.selectDevice(state.deviceAddress);
    }
  }, [state?.deviceAddress]);

  useEffect(() => () => clearScanTimer(), []);

  function rememberDevice(next: ScanResult[]) {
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
    rememberDevice([]);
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

  const link = LINK_LABELS[state?.linkState ?? 'disconnected'];

  if (!state) {
    return (
      <Screen title="Device" subtitle="Pair with the display on the handlebar.">
        <StateView glyph="·" title="Checking permissions" body="One moment." />
      </Screen>
    );
  }

  if (!state.bluetoothPermission) {
    return (
      <Screen title="Device" subtitle="Pair with the display on the handlebar.">
        <StateView
          glyph="!"
          title="Bluetooth permission needed"
          body="Android requires explicit permission before the app can scan for the HUD."
          action={{ label: 'Allow Bluetooth access', onPress: () => MapsNav.requestBluetoothPermissions() }}
        />
      </Screen>
    );
  }

  if (!state.bluetoothEnabled) {
    return (
      <Screen title="Device" subtitle="Pair with the display on the handlebar.">
        <StateView
          glyph="!"
          title="Bluetooth is off"
          body="Turn Bluetooth on, then come back to pair with the HUD."
          action={{ label: 'Open Bluetooth settings', onPress: () => MapsNav.openBluetoothSettings() }}
        />
      </Screen>
    );
  }

  return (
    <Screen
      title="Device"
      subtitle="Pair with the display on the handlebar."
      right={<Pill label={link.label} tone={link.tone} />}
    >
      {state.linkState === 'connected' ? (
        <Card title="Connected HUD">
          <View style={styles.identity}>
            <Text style={styles.deviceName}>ScootyHUD</Text>
            <Text style={styles.address}>{state.deviceAddress}</Text>
          </View>
          <Button label="Forget this HUD" variant="danger" onPress={confirmForget} />
        </Card>
      ) : (
        <Card title="Connection">
          {state.deviceAddress ? (
            <Text style={styles.body}>Saved HUD is not connected.</Text>
          ) : (
            <Text style={styles.body}>No HUD saved yet.</Text>
          )}
          {state.linkState === 'connecting' ? (
            <Text style={styles.meta}>Connecting…</Text>
          ) : (
            <>
              <Button
                label="Connect"
                variant="primary"
                onPress={() => (state.deviceAddress ? connect(state.deviceAddress) : startScan())}
              />
              {state.deviceAddress ? (
                <Button label="Scan for another HUD" onPress={startScan} />
              ) : null}
            </>
          )}
        </Card>
      )}

      {error ? (
        <StateView
          glyph="!"
          title="Connection problem"
          body={error}
          action={{ label: 'Try again', onPress: startScan }}
        />
      ) : phase === 'scanning' ? (
        <StateView glyph="·" title="Looking for ScootyHUD" body="Scanning nearby devices." />
      ) : phase === 'empty' ? (
        <StateView
          glyph="?"
          title="No HUD found"
          body="Make sure the display is powered and within a few metres."
          action={{ label: 'Scan again', onPress: startScan }}
        />
      ) : devices.length > 0 ? (
        <Card title="Nearby">
          {devices.map((device) => (
            <Row
              key={device.address}
              label={device.name ?? 'Unnamed device'}
              value={`${device.rssi} dBm`}
              onPress={() => connect(device.address)}
            />
          ))}
        </Card>
      ) : null}
    </Screen>
  );
}

function mergeDevice(devices: ScanResult[], device: ScanResult): ScanResult[] {
  const others = devices.filter((item) => item.address !== device.address);
  return [...others, device].sort((left, right) => right.rssi - left.rssi).slice(0, 8);
}

const styles = StyleSheet.create({
  body: {
    color: colors.muted,
    ...type.body,
  },
  meta: {
    color: colors.muted,
    ...type.meta,
  },
  identity: {
    gap: 2,
  },
  deviceName: {
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
  },
  address: {
    color: colors.faint,
    ...type.meta,
  },
});
