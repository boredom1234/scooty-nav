import { StyleSheet, Text } from 'react-native';
import MapsNav, { SetupState } from '../../modules/maps-nav/src/index';
import { colors } from '../theme';
import { Button, Card, Screen, StatusRow } from '../ui';

type Props = { state: SetupState | null };

export default function SetupScreen({ state }: Props) {
  return (
    <Screen title="Setup" subtitle="Two grants and the HUD can read Google Maps.">
      <Card title="Required grants">
        <StatusRow label="Notification access" ok={state?.notificationAccess ?? false} />
        <Button
          label="Open notification access"
          onPress={() => MapsNav.openNotificationAccessSettings()}
        />
        <StatusRow label="Battery unrestricted" ok={state?.batteryUnrestricted ?? false} />
        <Button label="Request battery exemption" onPress={() => MapsNav.requestBatteryExemption()} />
      </Card>

      <Card title="Sideloaded apps on Android 13 and newer">
        <Text style={styles.body}>
          Android blocks notification access for apps installed outside the Play Store. If the
          toggle in the notification list is greyed out, open App info, tap the three dot menu and
          choose Allow restricted settings, then try again.
        </Text>
        <Button label="Open app info" onPress={() => MapsNav.openAppInfo()} />
      </Card>

      <Card title="What gets recorded">
        <Text style={styles.body}>
          Only notifications from com.google.android.apps.maps are read. Everything else is
          discarded before it is looked at. Records stay in app storage until you pull them off with
          adb; nothing is uploaded.
        </Text>
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: {
    color: colors.muted,
    fontSize: 14,
    lineHeight: 20,
  },
});
