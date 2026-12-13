import { StyleSheet, Text, View } from 'react-native';
import { NavSnapshotEvent, SetupState } from '../../modules/maps-nav/src/index';
import { colors, space, type } from '../theme';
import { Card, Pill } from '../ui';

type Props = {
  state: SetupState;
  snapshot: NavSnapshotEvent | null;
};

const STATE_TONES: Record<NavSnapshotEvent['state'], 'good' | 'warn' | 'neutral'> = {
  navigating: 'good',
  rerouting: 'warn',
  arrived: 'good',
  idle: 'neutral',
};

export function HudPreviewCard({ state, snapshot }: Props) {
  if (!snapshot || snapshot.state === 'idle') {
    const linked = state.linkState === 'connected';
    return (
      <Card title="Live">
        <Text style={styles.idleTitle}>{linked ? 'Ready when you are' : 'No HUD link'}</Text>
        <Text style={styles.idleBody}>
          {linked
            ? 'Start navigation in Google Maps and the display will follow it.'
            : 'Connect the display below to send guidance to it.'}
        </Text>
      </Card>
    );
  }

  const eta =
    snapshot.etaHour != null && snapshot.etaMinute != null
      ? `${pad(snapshot.etaHour)}:${pad(snapshot.etaMinute)}`
      : null;
  const street = snapshot.street ?? snapshot.instruction ?? 'Guidance active';

  return (
    <Card title="Live">
      <View style={styles.header}>
        <Pill label={snapshot.state} tone={STATE_TONES[snapshot.state]} />
        {eta ? <Text style={styles.eta}>ETA {eta}</Text> : null}
      </View>
      <Text style={styles.distance}>{snapshot.distanceText ?? '--'}</Text>
      <Text style={styles.street} numberOfLines={2}>
        {street}
      </Text>
      {snapshot.remainingMeters != null ? (
        <Text style={styles.meta}>{formatRemaining(snapshot.remainingMeters)}</Text>
      ) : null}
    </Card>
  );
}

function formatRemaining(meters: number): string {
  if (meters >= 1000) return `${(meters / 1000).toFixed(1)} km left`;
  return `${Math.round(meters)} m left`;
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

const styles = StyleSheet.create({
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: space.xs,
  },
  eta: {
    color: colors.muted,
    ...type.meta,
  },
  distance: {
    color: colors.ink,
    ...type.hero,
    fontWeight: '700',
    letterSpacing: -1,
  },
  street: {
    color: colors.body,
    ...type.body,
  },
  meta: {
    color: colors.muted,
    ...type.meta,
  },
  idleTitle: {
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
  },
  idleBody: {
    color: colors.muted,
    ...type.body,
  },
});
