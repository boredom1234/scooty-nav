import { useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import MapsNav, { NavSnapshotEvent, SetupState, TestFrameKind } from '../../modules/maps-nav/src/index';
import { colors, fontSize, monospace, radius, space } from '../theme';
import { Button, Card, Pill, Screen } from '../ui';

const TEST_FRAMES: { kind: TestFrameKind; label: string }[] = [
  { kind: 'straight', label: 'Straight' },
  { kind: 'left', label: 'Left' },
  { kind: 'right', label: 'Right' },
  { kind: 'roundabout', label: 'Roundabout' },
  { kind: 'reroute', label: 'Reroute' },
  { kind: 'arrive', label: 'Arrive' },
];

type Props = { state: SetupState | null };

export default function StatusScreen({ state }: Props) {
  const [snapshot, setSnapshot] = useState<NavSnapshotEvent | null>(null);

  useEffect(() => {
    const subscription = MapsNav.addListener('onNavState', setSnapshot);
    return () => subscription.remove();
  }, []);

  const connected = state?.linkState === 'connected';
  const eta = snapshot?.etaHour != null && snapshot?.etaMinute != null
    ? `${pad(snapshot.etaHour)}:${pad(snapshot.etaMinute)}`
    : null;

  return (
    <Screen
      title="Status"
      subtitle="What the HUD is showing right now."
      right={<Pill label={connected ? 'Linked' : 'No link'} tone={connected ? 'good' : 'warn'} />}
    >
      <Card title="HUD preview">
        <View style={styles.preview}>
          <View style={styles.previewHeader}>
            <Text style={styles.previewState}>{snapshot ? snapshot.state : 'idle'}</Text>
            {snapshot?.iconId ? <Text style={styles.previewIcon}>icon {snapshot.iconId}</Text> : null}
          </View>
          <Text style={styles.previewDistance}>{snapshot?.distanceText ?? '--'}</Text>
          <Text style={styles.previewStreet} numberOfLines={2}>
            {snapshot?.street ?? snapshot?.instruction ?? 'Waiting for guidance'}
          </Text>
          <Text style={styles.previewTrip}>
            {snapshot?.remainingMeters != null ? `${snapshot.remainingMeters} m left` : ''}
            {eta ? `   ETA ${eta}` : ''}
          </Text>
        </View>
      </Card>

      <Card title="Test frames">
        <Text style={styles.hint}>
          Sends a fabricated frame through the same encoder and BLE link the live data uses.
        </Text>
        <View style={styles.grid}>
          {TEST_FRAMES.map((frame) => (
            <View key={frame.kind} style={styles.gridItem}>
              <Button label={frame.label} onPress={() => MapsNav.sendTestFrame(frame.kind)} />
            </View>
          ))}
        </View>
        {!connected && (
          <Text style={styles.warning}>Connect the HUD on the Device tab or nothing will appear.</Text>
        )}
      </Card>
    </Screen>
  );
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

const styles = StyleSheet.create({
  preview: {
    backgroundColor: colors.background,
    borderColor: colors.border,
    borderWidth: 1,
    borderRadius: radius.md,
    padding: space.lg,
    gap: space.sm,
  },
  previewHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  previewState: {
    color: colors.textFaint,
    fontSize: fontSize.label,
    fontWeight: '700',
    letterSpacing: 1.2,
    textTransform: 'uppercase',
  },
  previewIcon: {
    color: colors.textFaint,
    fontSize: fontSize.label,
  },
  previewDistance: {
    color: colors.text,
    fontFamily: monospace,
    fontSize: fontSize.display,
    fontWeight: '700',
  },
  previewStreet: {
    color: colors.warning,
    fontSize: fontSize.small,
  },
  previewTrip: {
    color: colors.textMuted,
    fontSize: fontSize.label,
  },
  hint: {
    color: colors.textMuted,
    fontSize: fontSize.small,
    lineHeight: 19,
  },
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: space.sm,
  },
  gridItem: {
    width: '47%',
    flexGrow: 1,
  },
  warning: {
    color: colors.warning,
    fontSize: fontSize.label,
  },
});
