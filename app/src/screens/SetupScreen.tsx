import { StyleSheet, Text, View } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors, fontSize, radius, space } from '../theme';
import { Button, Card, Pill, Screen } from '../ui';

type Props = { state: SetupState | null };

type StepProps = {
  index: number;
  title: string;
  detail: string;
  done: boolean;
  children: React.ReactNode;
};

function Step({ index, title, detail, done, children }: StepProps) {
  return (
    <View style={styles.step}>
      <View style={styles.stepHeader}>
        <View style={[styles.badge, done && styles.badgeDone]}>
          <Text style={[styles.badgeLabel, done && styles.badgeLabelDone]}>{done ? '✓' : index}</Text>
        </View>
        <View style={styles.stepText}>
          <Text style={styles.stepTitle}>{title}</Text>
          <Text style={styles.stepDetail}>{detail}</Text>
        </View>
        <Pill label={done ? 'Done' : 'Pending'} tone={done ? 'good' : 'warn'} />
      </View>
      <View style={styles.stepActions}>{children}</View>
    </View>
  );
}

export default function SetupScreen({ state }: Props) {
  return (
    <Screen title="Setup" subtitle="Three grants and the HUD can read Maps.">
      <Card title="Access">
        <Step
          index={1}
          title="Notification access"
          detail="Lets the app read Google Maps guidance."
          done={state?.notificationAccess ?? false}
        >
          <Button
            label="Open notification access"
            onPress={() => MapsNav.openNotificationAccessSettings()}
          />
        </Step>

        <Step
          index={2}
          title="Bluetooth permission"
          detail="Needed to talk to the HUD."
          done={state?.bluetoothPermission ?? false}
        >
          <Button
            label="Grant Bluetooth access"
            onPress={() => MapsNav.requestBluetoothPermissions()}
          />
        </Step>

        <Step
          index={3}
          title="Battery unrestricted"
          detail="Stops Samsung from killing the link mid-ride."
          done={state?.batteryUnrestricted ?? false}
        >
          <Button label="Request exemption" onPress={() => MapsNav.requestBatteryExemption()} />
        </Step>
      </Card>

      <Card title="If the toggle is greyed out">
        <Text style={styles.body}>
          Android blocks notification access for apps installed outside the Play Store. Open App
          info, tap the three dot menu, choose Allow restricted settings, then try step 1 again.
        </Text>
        <Button label="Open app info" onPress={() => MapsNav.openAppInfo()} />
      </Card>

      <Card title="Privacy">
        <Text style={styles.body}>
          Only com.google.android.apps.maps notifications are read, and only while capture is on.
          Nothing leaves the phone except over Bluetooth to your HUD.
        </Text>
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  step: {
    gap: space.sm,
  },
  stepHeader: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: space.md,
  },
  badge: {
    width: 26,
    height: 26,
    borderRadius: radius.pill,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  badgeDone: {
    backgroundColor: colors.accentDim,
    borderColor: colors.accent,
  },
  badgeLabel: {
    color: colors.textMuted,
    fontSize: fontSize.small,
    fontWeight: '700',
  },
  badgeLabelDone: {
    color: colors.accent,
  },
  stepText: {
    flex: 1,
    gap: 2,
  },
  stepTitle: {
    color: colors.text,
    fontSize: fontSize.body,
    fontWeight: '600',
  },
  stepDetail: {
    color: colors.textMuted,
    fontSize: fontSize.small,
    lineHeight: 18,
  },
  stepActions: {
    paddingLeft: 38,
  },
  body: {
    color: colors.textMuted,
    fontSize: fontSize.small,
    lineHeight: 19,
  },
});
