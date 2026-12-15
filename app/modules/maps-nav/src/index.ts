import { EventSubscription, requireNativeModule } from 'expo-modules-core';

export type LinkState = 'disconnected' | 'scanning' | 'connecting' | 'connected';

export type SetupState = {
  notificationAccess: boolean;
  batteryUnrestricted: boolean;
  captureEnabled: boolean;
  recordCount: number;
  lastCaptureAt: number | null;
  captureDirectory: string;
  bluetoothPermission: boolean;
  bluetoothEnabled: boolean;
  displayFlipped: boolean;
  lightTheme: boolean;
  callerNameEnabled: boolean;
  callerPermissions: boolean;
  linkState: LinkState;
  deviceAddress: string | null;
  deviceName: string | null;
};

export type ScanResult = {
  address: string;
  name: string | null;
  rssi: number;
};

export type LinkStateEvent = {
  state: LinkState;
  deviceName: string | null;
};

export type NavSnapshotEvent = {
  state: 'idle' | 'navigating' | 'rerouting' | 'arrived';
  distanceText?: string | null;
  distanceMeters?: number | null;
  street?: string | null;
  instruction?: string | null;
  etaHour?: number | null;
  etaMinute?: number | null;
  remainingMeters?: number | null;
  iconId?: number | null;
};

export type ErrorEvent = { message: string };

export type LogEntry = {
  time: number;
  level: 'INFO' | 'WARN' | 'ERROR';
  tag: string;
  message: string;
};

export type TestFrameKind =
  | 'straight'
  | 'slightLeft'
  | 'slightRight'
  | 'turnLeft'
  | 'turnRight'
  | 'sharpLeft'
  | 'sharpRight'
  | 'uTurn'
  | 'roundabout'
  | 'reroute'
  | 'arrive';

type MapsNavApi = {
  getSetupState(): Promise<SetupState>;
  openNotificationAccessSettings(): Promise<void>;
  openAppInfo(): Promise<void>;
  requestBatteryExemption(): Promise<void>;
  requestBluetoothPermissions(): Promise<boolean>;
  requestCallerPermissions(): Promise<boolean>;
  openBluetoothSettings(): Promise<void>;
  setCapture(enabled: boolean): Promise<void>;
  exportCapture(): Promise<string>;
  exportLogs(): Promise<string>;
  getLogs(): Promise<LogEntry[]>;
  clearLogs(): Promise<void>;
  startScan(): Promise<void>;
  stopScan(): Promise<void>;
  selectDevice(address: string): Promise<void>;
  forgetDevice(): Promise<void>;
  setDisplayFlipped(flipped: boolean): Promise<void>;
  setLightTheme(light: boolean): Promise<void>;
  setCallerNameEnabled(enabled: boolean): Promise<void>;
  setOtaMode(enabled: boolean): Promise<void>;
  sendTestFrame(kind: TestFrameKind): Promise<boolean>;
  addListener(event: 'onLinkState', listener: (payload: LinkStateEvent) => void): EventSubscription;
  addListener(event: 'onScanResult', listener: (payload: ScanResult) => void): EventSubscription;
  addListener(event: 'onNavState', listener: (payload: NavSnapshotEvent) => void): EventSubscription;
  addListener(event: 'onError', listener: (payload: ErrorEvent) => void): EventSubscription;
};

export default requireNativeModule<MapsNavApi>('MapsNav');
