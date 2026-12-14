import { useEffect, useState } from 'react';
import { Alert, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import MapsNav, { LogEntry, SetupState } from '../../modules/maps-nav/src/index';
import { DiagnosticsCard } from '../components/DiagnosticsCard';
import { colors, monospace, radius, space, type } from '../theme';
import { Button, Card, Screen } from '../ui';

const LEVELS = ['all', 'info', 'warn', 'error'] as const;
type LevelFilter = (typeof LEVELS)[number];
const MAX_ROWS = 80;

type Props = { state: SetupState | null; refresh: () => Promise<void> };

export default function DiagnosticsScreen({ state, refresh }: Props) {
  const [entries, setEntries] = useState<LogEntry[]>([]);
  const [filter, setFilter] = useState<LevelFilter>('all');

  useEffect(() => {
    let active = true;

    async function load() {
      const logs = await MapsNav.getLogs();
      if (active) setEntries(logs.slice().reverse());
    }

    load();
    const timer = setInterval(load, 2000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, []);

  const visible =
    filter === 'all' ? entries : entries.filter((entry) => entry.level.toLowerCase() === filter);

  function confirmClear() {
    Alert.alert('Clear the log?', 'This removes every recorded event from this phone.', [
      { text: 'Cancel', style: 'cancel' },
      {
        text: 'Clear',
        style: 'destructive',
        onPress: async () => {
          await MapsNav.clearLogs();
          setEntries([]);
        },
      },
    ]);
  }

  return (
    <Screen title="Diagnostics" subtitle="Inspect and record what the bridge is doing.">
      <Card title="Events">
        <View style={styles.filters}>
          {LEVELS.map((level) => (
            <Pressable
              key={level}
              onPress={() => setFilter(level)}
              accessibilityRole="button"
              accessibilityState={{ selected: filter === level }}
              style={[styles.filter, filter === level && styles.filterActive]}
            >
              <Text style={[styles.filterLabel, filter === level && styles.filterLabelActive]}>
                {level}
              </Text>
            </Pressable>
          ))}
        </View>

        <View style={styles.logViewport}>
          <ScrollView
            style={styles.logScroll}
            contentContainerStyle={styles.logContent}
            nestedScrollEnabled
            showsVerticalScrollIndicator
          >
            {visible.length === 0 ? (
              <Text style={styles.empty}>Nothing logged yet.</Text>
            ) : (
              visible.slice(0, MAX_ROWS).map((entry, index) => (
                <View key={`${entry.time}-${index}`} style={styles.logRow}>
                  <Text style={[styles.level, styles[`level${entry.level}`]]}>
                    {entry.level[0]}
                  </Text>
                  <Text style={styles.message}>
                    <Text style={styles.tag}>{entry.tag} </Text>
                    {entry.message}
                  </Text>
                </View>
              ))
            )}
          </ScrollView>
        </View>

        <Button label="Clear log" onPress={confirmClear} />
      </Card>

      <DiagnosticsCard state={state} refresh={refresh} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  filters: {
    flexDirection: 'row',
    gap: space.xs,
  },
  logViewport: {
    height: 260,
    borderColor: colors.line,
    borderWidth: 1,
    borderRadius: radius.sm,
    backgroundColor: colors.canvas,
  },
  logScroll: {
    flex: 1,
  },
  logContent: {
    padding: space.xs,
    gap: 2,
  },
  filter: {
    borderColor: colors.lineStrong,
    borderWidth: 1,
    borderRadius: radius.pill,
    paddingHorizontal: space.sm,
    paddingVertical: 5,
    minHeight: 44,
    justifyContent: 'center',
  },
  filterActive: {
    borderColor: colors.accent,
    backgroundColor: colors.accentSoft,
  },
  filterLabel: {
    color: colors.muted,
    ...type.micro,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  filterLabelActive: {
    color: colors.accentInk,
  },
  empty: {
    color: colors.muted,
    ...type.body,
  },
  logRow: {
    flexDirection: 'row',
    gap: space.xs,
    alignItems: 'flex-start',
  },
  level: {
    fontFamily: monospace,
    fontSize: 10,
    fontWeight: '700',
    width: 12,
    lineHeight: 16,
  },
  levelINFO: { color: colors.muted },
  levelWARN: { color: colors.warning },
  levelERROR: { color: colors.danger },
  message: {
    flex: 1,
    color: colors.body,
    fontFamily: monospace,
    fontSize: 10,
    lineHeight: 16,
  },
  tag: {
    color: colors.faint,
  },
});
