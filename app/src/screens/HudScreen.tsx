import { StyleSheet } from 'react-native';
import { NavSnapshotEvent, SetupState } from '../../modules/maps-nav/src/index';
import { ConnectCard } from '../components/ConnectCard';
import { HudPreviewCard } from '../components/HudPreviewCard';
import { PermissionsCard } from '../components/PermissionsCard';
import { Pill, Screen, StateView } from '../ui';

type Props = {
  state: SetupState | null;
  snapshot: NavSnapshotEvent | null;
  refresh: () => Promise<void>;
};

export default function HudScreen({ state, snapshot, refresh }: Props) {
  if (!state) {
    return (
      <Screen title="Scooty Nav">
        <StateView
          title="Checking permissions"
          body="Checking Bluetooth, notification access and battery."
        />
      </Screen>
    );
  }

  const connected = state.linkState === 'connected';

  return (
    <Screen
      title="Scooty Nav"
      subtitle="Guidance for the display on the handlebar."
      right={<Pill label={connected ? 'Linked' : 'No link'} tone={connected ? 'good' : 'warn'} />}
    >
      <HudPreviewCard state={state} snapshot={snapshot} />
      <ConnectCard state={state} refresh={refresh} />
      <PermissionsCard state={state} />
    </Screen>
  );
}
