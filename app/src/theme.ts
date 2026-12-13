import { Platform } from 'react-native';

export const colors = {
  canvas: '#1A1A19',
  surface1: '#232321',
  surface2: '#2D2D2A',
  line: '#343430',
  lineStrong: '#45453F',
  ink: '#F3F0E8',
  body: '#D8D4CB',
  muted: '#A7A49B',
  faint: '#7E7B73',
  accent: '#D97757',
  accentInk: '#F0B7A0',
  accentSoft: '#35241E',
  warning: '#D9A15A',
  danger: '#E2907F',
};

export const space = {
  xxs: 4,
  xs: 8,
  sm: 12,
  md: 16,
  lg: 22,
  xl: 28,
  xxl: 36,
};

export const gutter = 18;

export const radius = {
  sm: 10,
  md: 16,
  lg: 22,
  pill: 999,
};

export const type = {
  hero: { fontSize: 36, lineHeight: 40 },
  title: { fontSize: 17, lineHeight: 22 },
  body: { fontSize: 14, lineHeight: 20 },
  ui: { fontSize: 13, lineHeight: 18 },
  meta: { fontSize: 11, lineHeight: 16 },
  micro: { fontSize: 10, lineHeight: 14, letterSpacing: 1 },
};

export const monospace = Platform.select({ android: 'monospace', default: 'Courier' });
