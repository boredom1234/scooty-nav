import { Platform } from 'react-native';

export const colors = {
  background: '#0A0D10',
  surface: '#121820',
  surfaceRaised: '#182029',
  border: '#243040',
  text: '#E8EEF5',
  textMuted: '#8A9AAB',
  textFaint: '#5A6B7C',
  accent: '#2ECC71',
  warning: '#F5A623',
  danger: '#E74C3C',
  accentDim: 'rgba(46, 204, 113, 0.14)',
  warningDim: 'rgba(245, 166, 35, 0.14)',
  dangerDim: 'rgba(231, 76, 60, 0.14)',
};

export const space = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 24,
  xxl: 32,
};

export const radius = {
  sm: 8,
  md: 12,
  lg: 16,
  pill: 999,
};

export const fontSize = {
  label: 11,
  small: 13,
  body: 15,
  title: 20,
  display: 34,
};

export const monospace = Platform.select({ android: 'monospace', default: 'Courier' });
