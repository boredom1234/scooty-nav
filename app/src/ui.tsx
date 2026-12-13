import { ReactNode } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { colors, gutter, radius, space, type } from './theme';

type ScreenProps = {
  title: string;
  subtitle?: string;
  right?: ReactNode;
  children: ReactNode;
};

export function Screen({ title, subtitle, right, children }: ScreenProps) {
  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content}>
      <View style={styles.header}>
        <View style={styles.headerText}>
          <Text style={styles.title}>{title}</Text>
          {subtitle ? <Text style={styles.subtitle}>{subtitle}</Text> : null}
        </View>
        {right}
      </View>
      {children}
    </ScrollView>
  );
}

export function SectionLabel({ children, right }: { children: string; right?: ReactNode }) {
  return (
    <View style={styles.sectionLabelRow}>
      <Text style={styles.sectionLabel}>{children}</Text>
      {right}
    </View>
  );
}

export function Card({ title, children }: { title?: string; children: ReactNode }) {
  return (
    <View style={styles.card}>
      {title ? <Text style={styles.cardTitle}>{title}</Text> : null}
      {children}
    </View>
  );
}

type Tone = 'neutral' | 'good' | 'warn' | 'bad';

const toneText: Record<Tone, string> = {
  neutral: colors.muted,
  good: colors.accent,
  warn: colors.warning,
  bad: colors.danger,
};

const toneSurface: Record<Tone, string> = {
  neutral: colors.surface2,
  good: colors.accentSoft,
  warn: colors.surface2,
  bad: colors.surface2,
};

export function Pill({ label, tone = 'neutral' }: { label: string; tone?: Tone }) {
  return (
    <View style={[styles.pill, { backgroundColor: toneSurface[tone] }]}>
      <Text style={[styles.pillLabel, { color: toneText[tone] }]}>{label}</Text>
    </View>
  );
}

type RowProps = {
  label: string;
  value?: string;
  tone?: Tone;
  onPress?: () => void;
};

export function Row({ label, value, tone = 'neutral', onPress }: RowProps) {
  const content = (
    <View style={styles.row}>
      <Text style={styles.rowLabel} numberOfLines={1}>
        {label}
      </Text>
      {value ? <Text style={[styles.rowValue, { color: toneText[tone] }]}>{value}</Text> : null}
      {onPress ? <Text style={styles.chevron}>›</Text> : null}
    </View>
  );

  if (!onPress) return content;
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={value ? `${label}, ${value}` : label}
      style={({ pressed }) => [styles.rowPressable, pressed && styles.pressed]}
    >
      {content}
    </Pressable>
  );
}

type ButtonProps = {
  label: string;
  onPress: () => void;
  variant?: 'primary' | 'secondary' | 'danger';
  disabled?: boolean;
};

export function Button({ label, onPress, variant = 'secondary', disabled = false }: ButtonProps) {
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled}
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      style={({ pressed }) => [
        styles.button,
        variant === 'primary' && styles.buttonPrimary,
        variant === 'danger' && styles.buttonDanger,
        pressed && styles.pressed,
        disabled && styles.disabled,
      ]}
    >
      <Text
        style={[
          styles.buttonLabel,
          variant === 'primary' && styles.buttonLabelPrimary,
          variant === 'danger' && styles.buttonLabelDanger,
        ]}
      >
        {label}
      </Text>
    </Pressable>
  );
}

type StateViewProps = {
  glyph: string;
  title: string;
  body: string;
  action?: { label: string; onPress: () => void };
};

export function StateView({ glyph, title, body, action }: StateViewProps) {
  return (
    <View style={styles.state}>
      <Text style={styles.stateGlyph}>{glyph}</Text>
      <Text style={styles.stateTitle}>{title}</Text>
      <Text style={styles.stateBody}>{body}</Text>
      {action ? (
        <View style={styles.stateAction}>
          <Button label={action.label} onPress={action.onPress} variant="primary" />
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.canvas,
  },
  content: {
    padding: gutter,
    paddingBottom: space.xxl,
    gap: space.sm,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: space.sm,
    paddingTop: space.xs,
    paddingBottom: space.xs,
  },
  headerText: {
    flex: 1,
    gap: 2,
  },
  title: {
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
  },
  subtitle: {
    color: colors.muted,
    ...type.ui,
  },
  sectionLabelRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingTop: space.xs,
  },
  sectionLabel: {
    color: colors.faint,
    ...type.micro,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  card: {
    backgroundColor: colors.surface1,
    borderColor: colors.line,
    borderWidth: 1,
    borderRadius: radius.md,
    padding: space.md,
    gap: space.sm,
  },
  cardTitle: {
    color: colors.faint,
    ...type.micro,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  pill: {
    borderRadius: radius.pill,
    paddingHorizontal: space.sm,
    paddingVertical: space.xxs,
    alignSelf: 'flex-start',
  },
  pillLabel: {
    ...type.micro,
    fontWeight: '700',
    textTransform: 'uppercase',
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: space.xs,
    minHeight: 44,
  },
  rowPressable: {
    marginHorizontal: -space.sm,
    paddingHorizontal: space.sm,
    borderRadius: radius.sm,
  },
  rowLabel: {
    flex: 1,
    color: colors.ink,
    ...type.body,
  },
  rowValue: {
    ...type.meta,
    fontWeight: '600',
  },
  chevron: {
    color: colors.faint,
    fontSize: 20,
    lineHeight: 22,
  },
  button: {
    borderColor: colors.lineStrong,
    borderWidth: 1,
    borderRadius: radius.pill,
    minHeight: 46,
    paddingHorizontal: space.md,
    alignItems: 'center',
    justifyContent: 'center',
  },
  buttonPrimary: {
    backgroundColor: colors.accent,
    borderColor: colors.accent,
  },
  buttonDanger: {
    borderColor: colors.danger,
  },
  buttonLabel: {
    color: colors.ink,
    ...type.ui,
    fontWeight: '600',
  },
  buttonLabelPrimary: {
    color: colors.canvas,
  },
  buttonLabelDanger: {
    color: colors.danger,
  },
  pressed: {
    opacity: 0.75,
  },
  disabled: {
    opacity: 0.4,
  },
  state: {
    alignItems: 'center',
    gap: space.sm,
    paddingVertical: space.xl,
    paddingHorizontal: space.sm,
  },
  stateGlyph: {
    color: colors.faint,
    fontSize: 30,
    lineHeight: 34,
  },
  stateTitle: {
    color: colors.ink,
    ...type.title,
    fontWeight: '600',
    textAlign: 'center',
  },
  stateBody: {
    color: colors.muted,
    ...type.body,
    textAlign: 'center',
    maxWidth: 300,
  },
  stateAction: {
    paddingTop: space.xs,
    alignSelf: 'stretch',
  },
});
