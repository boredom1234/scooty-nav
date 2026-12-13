import { useCallback, useEffect, useState } from 'react';
import {
  Pressable,
  StatusBar as NativeStatusBar,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { StatusBar } from 'expo-status-bar';
import MapsNav, { SetupState } from './modules/maps-nav/src/index';
import DeviceScreen from './src/screens/DeviceScreen';
import SetupScreen from './src/screens/SetupScreen';
import StatusScreen from './src/screens/StatusScreen';
import { colors } from './src/theme';

const TABS = ['Setup', 'Device', 'Status'] as const;
type Tab = (typeof TABS)[number];

const REFRESH_INTERVAL_MS = 2000;

export default function App() {
  const [tab, setTab] = useState<Tab>('Setup');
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
        {tab === 'Setup' && <SetupScreen state={state} />}
        {tab === 'Device' && <DeviceScreen />}
        {tab === 'Status' && <StatusScreen state={state} refresh={refresh} />}
      </View>
      <View style={styles.tabs}>
        {TABS.map((name) => (
          <Pressable key={name} onPress={() => setTab(name)} style={styles.tab}>
            <Text style={[styles.tabLabel, tab === name && styles.tabLabelActive]}>{name}</Text>
          </Pressable>
        ))}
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
  },
  tab: {
    flex: 1,
    paddingVertical: 14,
    alignItems: 'center',
  },
  tabLabel: {
    color: colors.muted,
    fontSize: 13,
    fontWeight: '600',
  },
  tabLabelActive: {
    color: colors.accent,
  },
});
