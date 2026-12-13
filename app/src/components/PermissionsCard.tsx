import { StyleSheet, Text, View } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Button, Card, Pill } from '../ui';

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
    detail: 'Lets the app talk to the display.',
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

export function PermissionsCard({ state }: { state: SetupState }) {
  const isGranted = (key: StepKey) => Boolean(state[key]);
  const next = STEPS.find((step) => !isGranted(step.key));

  return (
    <Card title="Permissions">
      {next ? (
        <View style={styles.next}>
          <View style={styles.nextHeader}>
            <Text style={styles.nextTitle}>{next.title}</Text>
            <Pill label="Needed" tone="warn" />
          </View>
          <Text style={styles.detail}>{next.detail}</Text>
          <Button label={next.actionLabel} variant="primary" onPress={next.run} />
          {next.key === 'notificationAccess' ? (
            <>
              <Text style={styles.detail}>
                If the toggle is greyed out, open App info, tap the menu, and allow restricted
                settings.
              </Text>
              <Button label="Open app info" onPress={() => MapsNav.openAppInfo()} />
            </>
          ) : null}
        </View>
      ) : null}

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
  );
}

const styles = StyleSheet.create({
  next: {
    gap: space.xs,
    paddingBottom: space.xs,
  },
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
  detail: {
    color: colors.muted,
    ...type.body,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    minHeight: 36,
    gap: space.xs,
  },
  rowLabel: {
    flex: 1,
    color: colors.ink,
    ...type.body,
  },
});
