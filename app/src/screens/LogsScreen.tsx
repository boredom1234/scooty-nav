import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import MapsNav, { LogEntry, SetupState } from '../../modules/maps-nav/src/index';
import { DiagnosticsCard } from '../components/DiagnosticsCard';
import { colors, fontSize, monospace, radius, space } from '../theme';
import { Button, Card, Screen } from '../ui';

const LEVELS = ['all', 'info', 'warn', 'error'] as const;
type LevelFilter = (typeof LEVELS)[number];
const MAX_ROWS = 80;

type Props = { state: SetupState | null; refresh: () => Promise<void> };

export default function LogsScreen({ state, refresh }: Props) {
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

  async function clear() {
    await MapsNav.clearLogs();
    setEntries([]);
  }

  return (
    <Screen title="Logs" subtitle="What the native side is doing.">
      <Card title="Events">
        <View style={styles.filters}>
          {LEVELS.map((level) => (
            <Pressable
              key={level}
              onPress={() => setFilter(level)}
              style={[styles.filter, filter === level && styles.filterActive]}
            >
              <Text style={[styles.filterLabel, filter === level && styles.filterLabelActive]}>
                {level}
              </Text>
            </Pressable>
          ))}
        </View>

        {visible.length === 0 ? (
          <Text style={styles.empty}>Nothing logged yet.</Text>
        ) : (
          visible.slice(0, MAX_ROWS).map((entry, index) => (
            <View key={`${entry.time}-${index}`} style={styles.logRow}>
              <Text style={[styles.level, styles[`level${entry.level}`]]}>{entry.level[0]}</Text>
              <Text style={styles.message}>
                <Text style={styles.tag}>{entry.tag} </Text>
                {entry.message}
              </Text>
            </View>
          ))
        )}

        <Button label="Clear" onPress={clear} />
      </Card>

      <DiagnosticsCard state={state} refresh={refresh} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  filters: {
    flexDirection: 'row',
    gap: space.sm,
  },
  filter: {
    borderColor: colors.border,
    borderWidth: 1,
    borderRadius: radius.pill,
    paddingHorizontal: space.md,
    paddingVertical: 5,
  },
  filterActive: {
    borderColor: colors.accent,
    backgroundColor: colors.accentDim,
  },
  filterLabel: {
    color: colors.textMuted,
    fontSize: fontSize.label,
    textTransform: 'uppercase',
    fontWeight: '700',
  },
  filterLabelActive: {
    color: colors.accent,
  },
  empty: {
    color: colors.textMuted,
    fontSize: fontSize.small,
  },
  logRow: {
    flexDirection: 'row',
    gap: space.sm,
    alignItems: 'flex-start',
  },
  level: {
    fontFamily: monospace,
    fontSize: fontSize.label,
    fontWeight: '700',
    width: 12,
  },
  levelINFO: { color: colors.textMuted },
  levelWARN: { color: colors.warning },
  levelERROR: { color: colors.danger },
  message: {
    flex: 1,
    color: colors.text,
    fontFamily: monospace,
    fontSize: fontSize.label,
    lineHeight: 17,
  },
  tag: {
    color: colors.textFaint,
  },
});
