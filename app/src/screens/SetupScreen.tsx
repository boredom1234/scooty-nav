import { StyleSheet, Text, View } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Button, Card, Pill, Screen, StateView } from '../ui';

type Props = { state: SetupState | null };

type StepKey = 'notificationAccess' | 'bluetoothPermission' | 'batteryUnrestricted';

type Step = {
  key: StepKey;
  title: string;
  detail: string;
  actionLabel: string;
  run: () => Promise<unknown>;
};

const STEPS: Step[] = [
  {
    key: 'notificationAccess',
    title: 'Notification access',
    detail: 'Lets the app read Google Maps guidance.',
    actionLabel: 'Allow notification access',
    run: () => MapsNav.openNotificationAccessSettings(),
  },
  {
    key: 'bluetoothPermission',
    title: 'Bluetooth',
    detail: 'Talks to the display on the handlebar.',
    actionLabel: 'Allow Bluetooth access',
    run: () => MapsNav.requestBluetoothPermissions(),
  },
  {
    key: 'batteryUnrestricted',
    title: 'Battery',
    detail: 'Keeps the link alive for a whole ride.',
    actionLabel: 'Request battery exemption',
    run: () => MapsNav.requestBatteryExemption(),
  },
];

export default function SetupScreen({ state }: Props) {
  const isGranted = (key: StepKey) => Boolean(state?.[key]);
  const next = STEPS.find((step) => !isGranted(step.key));

  return (
    <Screen title="Setup" subtitle="Three permissions let the HUD follow Maps.">
      {next ? (
        <Card>
          <View style={styles.nextHeader}>
            <Text style={styles.nextTitle}>{next.title}</Text>
            <Pill label="Needed" tone="warn" />
          </View>
          <Text style={styles.body}>{next.detail}</Text>
          <Button label={next.actionLabel} variant="primary" onPress={next.run} />
        </Card>
      ) : (
        <StateView glyph="✓" title="You are set" body="Every permission the HUD needs is granted." />
      )}

      <Card title="Permissions">
        {STEPS.map((step) => (
          <View key={step.key} style={styles.row}>
            <Text style={styles.rowLabel}>{step.title}</Text>
            <Pill
              label={isGranted(step.key) ? 'Granted' : 'Pending'}
              tone={isGranted(step.key) ? 'good' : 'neutral'}
            />
          </View>
        ))}
      </Card>

      <Card title="If the toggle is greyed out">
        <Text style={styles.body}>
          Android blocks notification access for sideloaded apps. Open App info, tap the three dot
          menu, choose Allow restricted settings, then try again.
        </Text>
        <Button label="Open app info" onPress={() => MapsNav.openAppInfo()} />
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  nextHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.xs,
  },
  nextTitle: {
    flex: 1,
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
  },
  body: {
    color: colors.muted,
    ...type.body,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    minHeight: 40,
    gap: space.xs,
  },
  rowLabel: {
    flex: 1,
    color: colors.ink,
    ...type.body,
  },
});
