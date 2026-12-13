import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Switch, Text, View } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors } from '../theme';
import { Button, Card, Screen, StatusRow } from '../ui';

const MANEUVERS = [
  'Straight',
  'Left',
  'Right',
  'Slight left',
  'Slight right',
  'Sharp left',
  'Sharp right',
  'U-turn',
  'Roundabout',
  'Merge / fork',
  'Keep left',
  'Keep right',
  'Arrive',
  'Reroute',
  'Screen off 2 min',
];

type Props = { state: SetupState | null; refresh: () => Promise<void> };

export default function StatusScreen({ state, refresh }: Props) {
  const [covered, setCovered] = useState<string[]>([]);
  const [exportCommand, setExportCommand] = useState('');

  useEffect(() => {
    MapsNav.exportCapture()
      .then(setExportCommand)
      .catch(() => setExportCommand(''));
  }, []);

  function toggleManeuver(maneuver: string) {
    setCovered((previous) =>
      previous.includes(maneuver)
        ? previous.filter((item) => item !== maneuver)
        : [...previous, maneuver]
    );
  }

  async function toggleCapture(enabled: boolean) {
    await MapsNav.setCapture(enabled);
    await refresh();
  }

  const lastCapture = state?.lastCaptureAt ? new Date(state.lastCaptureAt) : null;

  return (
    <Screen title="Status" subtitle="Live capture state and the ride checklist.">
      <Card title="Capture">
        <View style={styles.switchRow}>
          <Text style={styles.switchLabel}>Recording Maps notifications</Text>
          <Switch
            value={state?.captureEnabled ?? false}
            onValueChange={toggleCapture}
            trackColor={{ false: colors.border, true: colors.accent }}
            thumbColor={colors.text}
          />
        </View>
        <StatusRow
          label="Notification access"
          ok={state?.notificationAccess ?? false}
          value={state?.notificationAccess ? 'granted' : 'missing'}
        />
        <StatusRow label="Records" ok={(state?.recordCount ?? 0) > 0} value={String(state?.recordCount ?? 0)} />
        <StatusRow
          label="Last record"
          ok={lastCapture !== null}
          value={lastCapture ? lastCapture.toLocaleTimeString() : 'none'}
        />
        <Button label="Refresh" onPress={refresh} />
      </Card>

      <Card title={`Maneuvers covered (${covered.length} of ${MANEUVERS.length})`}>
        <View style={styles.chips}>
          {MANEUVERS.map((maneuver) => {
            const isCovered = covered.includes(maneuver);
            return (
              <Pressable
                key={maneuver}
                onPress={() => toggleManeuver(maneuver)}
                style={[styles.chip, isCovered && styles.chipCovered]}
              >
                <Text style={[styles.chipLabel, isCovered && styles.chipLabelCovered]}>
                  {maneuver}
                </Text>
              </Pressable>
            );
          })}
        </View>
        <Button label="Reset checklist" onPress={() => setCovered([])} />
      </Card>

      <Card title="Pull the captures">
        <Text style={styles.body}>
          Run this on the laptop with the phone connected, from the app/ folder.
        </Text>
        <Text style={styles.command} selectable>
          {exportCommand || '…'}
        </Text>
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  switchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 12,
  },
  switchLabel: {
    color: colors.text,
    fontSize: 15,
    flex: 1,
  },
  chips: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  chip: {
    borderColor: colors.border,
    borderWidth: 1,
    borderRadius: 999,
    paddingHorizontal: 12,
    paddingVertical: 7,
  },
  chipCovered: {
    borderColor: colors.accent,
    backgroundColor: 'rgba(46, 204, 113, 0.12)',
  },
  chipLabel: {
    color: colors.muted,
    fontSize: 13,
  },
  chipLabelCovered: {
    color: colors.accent,
    fontWeight: '600',
  },
  body: {
    color: colors.muted,
    fontSize: 14,
    lineHeight: 20,
  },
  command: {
    color: colors.text,
    fontSize: 12,
    fontFamily: 'monospace',
  },
});
