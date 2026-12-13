import { useCallback, useEffect, useState } from 'react';
import { Pressable, StatusBar as NativeStatusBar, StyleSheet, Text, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import MapsNav, { NavSnapshotEvent, SetupState } from './modules/maps-nav/src/index';
import DiagnosticsScreen from './src/screens/DiagnosticsScreen';
import HudScreen from './src/screens/HudScreen';
import { colors, radius, space, type } from './src/theme';

const TABS = [
  { key: 'hud', label: 'HUD' },
  { key: 'diagnostics', label: 'Diagnostics' },
] as const;

export type TabKey = (typeof TABS)[number]['key'];

const REFRESH_INTERVAL_MS = 2000;

export default function App() {
  const [tab, setTab] = useState<TabKey>('hud');
  const [state, setState] = useState<SetupState | null>(null);
  const [snapshot, setSnapshot] = useState<NavSnapshotEvent | null>(null);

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

  useEffect(() => {
    const subscription = MapsNav.addListener('onNavState', setSnapshot);
    return () => subscription.remove();
  }, []);

  useEffect(() => {
    const subscription = MapsNav.addListener('onLinkState', (event) => {
      setState((previous) =>
        previous
          ? {
              ...previous,
              linkState: event.state,
              deviceName: event.deviceName ?? previous.deviceName,
            }
          : previous
      );
    });
    return () => subscription.remove();
  }, []);

  return (
    <View style={styles.root}>
      <View style={styles.statusBarSpacer} />
      <StatusBar style="light" />

      <View style={styles.content}>
        {tab === 'hud' && <HudScreen state={state} snapshot={snapshot} refresh={refresh} />}
        {tab === 'diagnostics' && <DiagnosticsScreen state={state} refresh={refresh} />}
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
    backgroundColor: colors.canvas,
  },
  content: {
    flex: 1,
  },
  statusBarSpacer: {
    height: NativeStatusBar.currentHeight ?? 0,
    backgroundColor: colors.canvas,
  },
  tabs: {
    flexDirection: 'row',
    borderTopColor: colors.line,
    borderTopWidth: 1,
    backgroundColor: colors.canvas,
    paddingTop: space.xs,
  },
  tab: {
    flex: 1,
    alignItems: 'center',
    paddingBottom: space.sm,
    gap: 6,
    minHeight: 48,
  },
  indicator: {
    width: 14,
    height: 2,
    borderRadius: radius.pill,
    backgroundColor: 'transparent',
  },
  indicatorActive: {
    backgroundColor: colors.accent,
  },
  tabLabel: {
    color: colors.faint,
    ...type.micro,
    fontWeight: '600',
  },
  tabLabelActive: {
    color: colors.ink,
  },
});
