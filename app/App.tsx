import { useCallback, useEffect, useState } from 'react';
import { Pressable, StatusBar as NativeStatusBar, StyleSheet, Text, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import MapsNav, { SetupState } from './modules/maps-nav/src/index';
import DeviceScreen from './src/screens/DeviceScreen';
import LogsScreen from './src/screens/LogsScreen';
import SetupScreen from './src/screens/SetupScreen';
import StatusScreen from './src/screens/StatusScreen';
import { colors, fontSize, radius, space } from './src/theme';

const TABS = [
  { key: 'setup', label: 'Setup' },
  { key: 'device', label: 'Device' },
  { key: 'status', label: 'Status' },
  { key: 'logs', label: 'Logs' },
] as const;

type TabKey = (typeof TABS)[number]['key'];

const REFRESH_INTERVAL_MS = 2000;

export default function App() {
  const [tab, setTab] = useState<TabKey>('setup');
  const [state, setState] = useState<SetupState | null>(null);

  const refresh = useCallback(async () => {
    try {
      setState(await MapsNav.getSetupState());
    } catch {
      setState(null);
    }
  }, []);

  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, REFRESH_INTERVAL_MS);
    return () => clearInterval(timer);
  }, [refresh]);

  return (
    <View style={styles.root}>
      <View style={styles.statusBarSpacer} />
      <StatusBar style="light" />

      <View style={styles.content}>
        {tab === 'setup' && <SetupScreen state={state} />}
        {tab === 'device' && <DeviceScreen state={state} refresh={refresh} />}
        {tab === 'status' && <StatusScreen state={state} />}
        {tab === 'logs' && <LogsScreen state={state} refresh={refresh} />}
      </View>

      <View style={styles.tabs}>
        {TABS.map((item) => {
          const active = tab === item.key;
          return (
            <Pressable
              key={item.key}
              onPress={() => setTab(item.key)}
              accessibilityRole="tab"
              accessibilityState={{ selected: active }}
              style={styles.tab}
            >
              <View style={[styles.indicator, active && styles.indicatorActive]} />
              <Text style={[styles.tabLabel, active && styles.tabLabelActive]}>{item.label}</Text>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
    backgroundColor: colors.background,
  },
  content: {
    flex: 1,
  },
  statusBarSpacer: {
    height: NativeStatusBar.currentHeight ?? 0,
    backgroundColor: colors.background,
  },
  tabs: {
    flexDirection: 'row',
    borderTopColor: colors.border,
    borderTopWidth: 1,
    backgroundColor: colors.surface,
    paddingTop: space.sm,
  },
  tab: {
    flex: 1,
    alignItems: 'center',
    paddingBottom: space.md,
    gap: 6,
  },
  indicator: {
    width: 16,
    height: 3,
    borderRadius: radius.pill,
    backgroundColor: 'transparent',
  },
  indicatorActive: {
    backgroundColor: colors.accent,
  },
  tabLabel: {
    color: colors.textFaint,
    fontSize: fontSize.label,
    fontWeight: '700',
    letterSpacing: 0.4,
  },
  tabLabelActive: {
    color: colors.text,
  },
});
