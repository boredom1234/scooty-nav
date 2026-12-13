import { StyleSheet, Text, View } from 'react-native';
import { NavSnapshotEvent, SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Card, Pill, Screen, StateView } from '../ui';

type Props = {
  state: SetupState | null;
  snapshot: NavSnapshotEvent | null;
  onNavigate: (tab: 'setup' | 'device') => void;
};

const STATE_TONES: Record<NavSnapshotEvent['state'], 'good' | 'warn' | 'neutral'> = {
  navigating: 'good',
  rerouting: 'warn',
  arrived: 'good',
  idle: 'neutral',
};

export default function StatusScreen({ state, snapshot, onNavigate }: Props) {
  if (!state) {
    return (
      <Screen title="Status">
        <StateView glyph="·" title="Checking permissions" body="One moment." />
      </Screen>
    );
  }

  if (!state.notificationAccess) {
    return (
      <Screen title="Status">
        <StateView
          glyph="!"
          title="Setup needed"
          body="The app cannot read Google Maps yet. Grant notification access to continue."
          action={{ label: 'Open Setup', onPress: () => onNavigate('setup') }}
        />
      </Screen>
    );
  }

  if (state.linkState !== 'connected') {
    return (
      <Screen title="Status">
        <StateView
          glyph="?"
          title="HUD is not connected"
          body="Connect the display so guidance can reach it."
          action={{ label: 'Go to Device', onPress: () => onNavigate('device') }}
        />
      </Screen>
    );
  }

  if (!snapshot) {
    return (
      <Screen title="Status" right={<Pill label="Connected" tone="good" />}>
        <StateView
          glyph="·"
          title="Ready when you are"
          body="Start navigation in Google Maps. The display will follow it."
        />
      </Screen>
    );
  }

  const eta =
    snapshot.etaHour != null && snapshot.etaMinute != null
      ? `${pad(snapshot.etaHour)}:${pad(snapshot.etaMinute)}`
      : null;
  const street = snapshot.street ?? snapshot.instruction ?? 'Guidance active';

  return (
    <Screen title="Status" right={<Pill label="Connected" tone="good" />}>
      <Card>
        <View style={styles.previewHeader}>
          <Text style={styles.sectionLabel}>Live</Text>
          <Pill label={snapshot.state} tone={STATE_TONES[snapshot.state]} />
        </View>
        <Text style={styles.distance}>{snapshot.distanceText ?? '--'}</Text>
        <Text style={styles.street} numberOfLines={2}>
          {street}
        </Text>
        <Text style={styles.meta}>
          {snapshot.remainingMeters != null ? `${snapshot.remainingMeters} m left` : ''}
          {eta ? `   ETA ${eta}` : ''}
        </Text>
      </Card>
    </Screen>
  );
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

const styles = StyleSheet.create({
  previewHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.xs,
  },
  sectionLabel: {
    color: colors.faint,
    ...type.micro,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  distance: {
    color: colors.ink,
    ...type.hero,
    fontWeight: '700',
  },
  street: {
    color: colors.body,
    ...type.body,
  },
  meta: {
    color: colors.muted,
    ...type.meta,
  },
});
