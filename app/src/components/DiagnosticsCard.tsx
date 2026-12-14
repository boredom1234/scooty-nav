import { useEffect, useState } from 'react';
import { Linking, Pressable, StyleSheet, Switch, Text, View } from 'react-native';
import MapsNav, { SetupState, TestFrameKind } from '../../modules/maps-nav/src/index';
import { colors, monospace, radius, space, type } from '../theme';
import { Button, Card } from '../ui';

const TEST_FRAMES: { kind: TestFrameKind; label: string }[] = [
  { kind: 'straight', label: 'Straight' },
  { kind: 'slightLeft', label: 'Slight left' },
  { kind: 'slightRight', label: 'Slight right' },
  { kind: 'turnLeft', label: 'Turn left' },
  { kind: 'turnRight', label: 'Turn right' },
  { kind: 'sharpLeft', label: 'Sharp left' },
  { kind: 'sharpRight', label: 'Sharp right' },
  { kind: 'uTurn', label: 'U-turn' },
  { kind: 'roundabout', label: 'Roundabout' },
  { kind: 'reroute', label: 'Reroute' },
  { kind: 'arrive', label: 'Arrive' },
];

const FIRMWARE_RELEASE_URL = 'https://github.com/boredom1234/scooty-nav/releases/latest';

const MANEUVERS = [
  'Straight',
  'Left',
  'Right',
  'Slight turns',
  'Sharp turns',
  'U-turn',
  'Roundabout',
  'Merge / fork',
  'Arrive',
  'Reroute',
  'Screen off',
];

type Props = { state: SetupState | null; refresh: () => Promise<void> };

export function DiagnosticsCard({ state, refresh }: Props) {
  const [commands, setCommands] = useState({ capture: '', logs: '' });
  const [covered, setCovered] = useState<string[]>([]);
  const [lastFrame, setLastFrame] = useState<string | null>(null);
  const [otaNotice, setOtaNotice] = useState<string | null>(null);
  const connected = state?.linkState === 'connected';

  useEffect(() => {
    Promise.all([MapsNav.exportCapture(), MapsNav.exportLogs()])
      .then(([capture, logs]) => setCommands({ capture, logs }))
      .catch(() => setCommands({ capture: '', logs: '' }));
  }, []);

  async function toggleCapture(enabled: boolean) {
    await MapsNav.setCapture(enabled);
    await refresh();
  }

  function toggleManeuver(maneuver: string) {
    setCovered((previous) =>
      previous.includes(maneuver)
        ? previous.filter((item) => item !== maneuver)
        : [...previous, maneuver]
    );
  }

  function openFirmwareRelease() {
    Linking.openURL(FIRMWARE_RELEASE_URL);
  }

  async function sendFrame(kind: TestFrameKind, label: string) {
    await MapsNav.sendTestFrame(kind);
    setLastFrame(label);
  }

  async function setOta(enabled: boolean) {
    await MapsNav.setOtaMode(enabled);
    setOtaNotice(enabled ? 'OTA mode requested. Join ScootyHUD-OTA.' : 'OTA cancel requested.');
  }

  return (
    <>
      <Card title="Test frames">
        <Text style={styles.body}>
          Sends a fabricated frame through the same encoder and Bluetooth link the live data uses.
        </Text>
        <View style={styles.grid}>
          {TEST_FRAMES.map((frame) => (
            <View key={frame.kind} style={styles.gridItem}>
              <Button label={frame.label} onPress={() => sendFrame(frame.kind, frame.label)} />
            </View>
          ))}
        </View>
        {lastFrame ? <Text style={styles.meta}>Last sent: {lastFrame}</Text> : null}
      </Card>

      <Card title="Capture">
        <View style={styles.switchRow}>
          <Text style={styles.switchLabel}>Record Maps notifications</Text>
          <Switch
            accessibilityLabel="Record Maps notifications"
            value={state?.captureEnabled ?? false}
            onValueChange={toggleCapture}
            trackColor={{ false: colors.line, true: colors.accent }}
            thumbColor={colors.ink}
          />
        </View>
        <Text style={styles.meta}>
          {state?.recordCount ?? 0} records · last{' '}
          {state?.lastCaptureAt ? new Date(state.lastCaptureAt).toLocaleTimeString() : 'never'}
        </Text>
        <Text style={styles.command} selectable>
          {commands.capture}
        </Text>
        <Text style={styles.command} selectable>
          {commands.logs}
        </Text>
      </Card>

      <Card title="Firmware update">
        <Text style={styles.body}>
          Download the firmware first, then enable OTA mode and join the HUD network.
        </Text>
        <Button label="Download firmware" onPress={openFirmwareRelease} />
        <Button
          label="Enable OTA mode"
          variant="primary"
          disabled={!connected}
          onPress={() => setOta(true)}
        />
        <Button
          label="Cancel OTA mode"
          disabled={!connected}
          onPress={() => setOta(false)}
        />
        {otaNotice ? (
          <Text style={styles.meta} accessibilityLiveRegion="polite">
            {otaNotice}
          </Text>
        ) : null}
        {connected ? null : <Text style={styles.meta}>Connect the HUD first.</Text>}
        <Text style={styles.meta}>Wi-Fi ScootyHUD-OTA · http://192.168.4.1</Text>
        <Text style={styles.meta}>Open network, closes after 3 minutes.</Text>
        <Text style={styles.meta}>Turn mobile data off if the page does not open.</Text>
      </Card>

      <Card title={`Ride checklist ${covered.length}/${MANEUVERS.length}`}>
        <View style={styles.chips}>
          {MANEUVERS.map((maneuver) => {
            const isCovered = covered.includes(maneuver);
            return (
              <Pressable
                key={maneuver}
                onPress={() => toggleManeuver(maneuver)}
                accessibilityRole="button"
                accessibilityState={{ selected: isCovered }}
                style={[styles.chip, isCovered && styles.chipCovered]}
              >
                <Text style={[styles.chipLabel, isCovered && styles.chipLabelCovered]}>
                  {maneuver}
                </Text>
              </Pressable>
            );
          })}
        </View>
      </Card>
    </>
  );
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
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: space.xs,
  },
  gridItem: {
    width: '47%',
    flexGrow: 1,
  },
  switchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.sm,
    minHeight: 44,
  },
  switchLabel: {
    flex: 1,
    color: colors.ink,
    ...type.body,
  },
  command: {
    color: colors.faint,
    fontFamily: monospace,
    fontSize: 10,
  },
  chips: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: space.xs,
  },
  chip: {
    borderColor: colors.lineStrong,
    borderWidth: 1,
    borderRadius: radius.pill,
    paddingHorizontal: space.sm,
    paddingVertical: 6,
    minHeight: 44,
    justifyContent: 'center',
  },
  chipCovered: {
    borderColor: colors.accent,
    backgroundColor: colors.accentSoft,
  },
  chipLabel: {
    color: colors.muted,
    ...type.meta,
  },
  chipLabelCovered: {
    color: colors.accentInk,
    fontWeight: '600',
  },
});
