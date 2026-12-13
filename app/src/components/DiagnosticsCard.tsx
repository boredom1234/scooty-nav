import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Switch, Text, View } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors, fontSize, monospace, radius, space } from '../theme';
import { Button, Card } from '../ui';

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
  const [commands, setCommands] = useState<{ capture: string; logs: string }>({ capture: '', logs: '' });
  const [covered, setCovered] = useState<string[]>([]);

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

  return (
    <>
      <Card title="Diagnostics">
        <View style={styles.switchRow}>
          <Text style={styles.switchLabel}>Record Maps notifications</Text>
          <Switch
            value={state?.captureEnabled ?? false}
            onValueChange={toggleCapture}
            trackColor={{ false: colors.border, true: colors.accent }}
            thumbColor={colors.text}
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

      <Card title={`Ride checklist ${covered.length}/${MANEUVERS.length}`}>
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
    </>
  );
}

const styles = StyleSheet.create({
  switchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.md,
  },
  switchLabel: {
    color: colors.text,
    fontSize: fontSize.body,
    flex: 1,
  },
  meta: {
    color: colors.textMuted,
    fontSize: fontSize.label,
  },
  command: {
    color: colors.textFaint,
    fontFamily: monospace,
    fontSize: fontSize.label,
  },
  chips: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: space.sm,
  },
  chip: {
    borderColor: colors.border,
    borderWidth: 1,
    borderRadius: radius.pill,
    paddingHorizontal: space.md,
    paddingVertical: 6,
  },
  chipCovered: {
    borderColor: colors.accent,
    backgroundColor: colors.accentDim,
  },
  chipLabel: {
    color: colors.textMuted,
    fontSize: fontSize.label,
  },
  chipLabelCovered: {
    color: colors.accent,
    fontWeight: '700',
  },
});
