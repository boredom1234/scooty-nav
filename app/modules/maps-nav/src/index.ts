import { requireNativeModule } from 'expo-modules-core';

export type SetupState = {
  notificationAccess: boolean;
  batteryUnrestricted: boolean;
  captureEnabled: boolean;
  recordCount: number;
  lastCaptureAt: number | null;
  captureDirectory: string;
};

type MapsNavModule = {
  getSetupState(): Promise<SetupState>;
  openNotificationAccessSettings(): Promise<void>;
  openAppInfo(): Promise<void>;
  requestBatteryExemption(): Promise<void>;
  setCapture(enabled: boolean): Promise<void>;
  exportCapture(): Promise<string>;
  startScan(): Promise<void>;
  stopScan(): Promise<void>;
  selectDevice(address: string): Promise<void>;
  forgetDevice(): Promise<void>;
  sendTestFrame(kind: string): Promise<void>;
};

export default requireNativeModule<MapsNavModule>('MapsNav');
