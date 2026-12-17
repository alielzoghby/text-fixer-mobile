import { StatusBar } from 'expo-status-bar';
import * as Updates from 'expo-updates';
import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  AppState,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from 'react-native';

import TextFixer, { Action, Settings, SettingsChange } from './modules/text-fixer-native';

const TONES: Settings['tone'][] = ['professional', 'friendly', 'casual', 'formal'];
const LANGUAGES = ['Arabic', 'English', 'French', 'German', 'Spanish', 'Turkish'];
const ACCENT = '#5B5FC7';

export default function App() {
  const [settings, setSettings] = useState<Settings>(() => TextFixer.getSettings());
  const [baseUrl, setBaseUrl] = useState(settings.baseUrl);
  const [apiKey, setApiKey] = useState('');
  const [serviceOn, setServiceOn] = useState(() => TextFixer.isBubbleServiceOn());
  const [status, setStatus] = useState<{ text: string; ok: boolean } | null>(null);
  const [checking, setChecking] = useState(false);
  const [draft, setDraft] = useState('');
  const [result, setResult] = useState('');
  const [working, setWorking] = useState<Action | null>(null);
  // The server box is only needed until a key is saved and works; "Server settings" brings it back.
  const [editingServer, setEditingServer] = useState(() => !settings.hasApiKey);

  // Coming back from Android's Accessibility settings: show whether the service is on now.
  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') setServiceOn(TextFixer.isBubbleServiceOn());
    });
    return () => sub.remove();
  }, []);

  const save = useCallback((change: SettingsChange) => {
    setSettings(TextFixer.saveSettings(change));
  }, []);

  const saveServer = async () => {
    const change: SettingsChange = { baseUrl: baseUrl.trim() };
    if (apiKey.trim()) change.apiKey = apiKey.trim();
    save(change);
    setApiKey('');
    setChecking(true);
    setStatus(null);
    try {
      const model = await TextFixer.checkServer();
      setStatus({ text: `Connected · default model ${model}`, ok: true });
      setEditingServer(false);
    } catch (e) {
      setStatus({ text: e instanceof Error ? e.message : String(e), ok: false });
    } finally {
      setChecking(false);
    }
  };

  const tryIt = async (action: Action) => {
    if (!draft.trim()) return;
    setWorking(action);
    setResult('');
    try {
      setResult(await TextFixer.fixText(draft.trim(), action));
    } catch (e) {
      setResult('✗ ' + (e instanceof Error ? e.message : String(e)));
    } finally {
      setWorking(null);
    }
  };

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      <StatusBar style="light" />
      <Text style={styles.title}>✨ Text Fixer</Text>
      <Text style={styles.muted}>
        Select text in any app, then tap <Text style={styles.bold}>✨ Fix</Text> or{' '}
        <Text style={styles.bold}>✨ Translate</Text> in the menu next to Copy / Paste (sometimes under ⋮).
      </Text>
      <Text style={styles.muted}>
        Samsung hides them at first: in that menu tap ⋮ → <Text style={styles.bold}>Manage apps</Text>, turn on both
        Text Fixer entries (✨ Fix and ✨ Translate), then select the text again.
      </Text>

      {status?.ok && !editingServer && <Text style={styles.ok}>{status.text}</Text>}

      {editingServer && (
        <Section title="Server">
          <Label text="Address" />
          <TextInput
            style={styles.input}
            value={baseUrl}
            onChangeText={setBaseUrl}
            autoCapitalize="none"
            autoCorrect={false}
            keyboardType="url"
          />
          <Label text="API key (the server's API_SECRET)" />
          <TextInput
            style={styles.input}
            value={apiKey}
            onChangeText={setApiKey}
            secureTextEntry
            autoCapitalize="none"
            autoCorrect={false}
            placeholder={settings.hasApiKey ? 'Saved ✓ (type to replace)' : 'Paste the key'}
            placeholderTextColor="#777"
          />
          <Button label={checking ? 'Checking…' : 'Save and check'} onPress={saveServer} disabled={checking} />
          {status && <Text style={[styles.status, { color: status.ok ? '#6fd08c' : '#ff8a8a' }]}>{status.text}</Text>}
          {settings.hasApiKey && (
            <Pressable onPress={() => setEditingServer(false)}>
              <Text style={styles.link}>Hide</Text>
            </Pressable>
          )}
        </Section>
      )}

      <Section title="Tone">
        <Chips values={TONES} selected={settings.tone} onPick={(tone) => save({ tone })} />
      </Section>

      <Section title="Translate to">
        <Chips values={LANGUAGES} selected={settings.translateTo} onPick={(translateTo) => save({ translateTo })} />
      </Section>

      <Section title="Floating button">
        <View style={styles.row}>
          <Text style={styles.text}>Show ✨ next to the text box</Text>
          <Switch
            value={settings.bubbleEnabled}
            onValueChange={(bubbleEnabled) => save({ bubbleEnabled })}
            trackColor={{ true: ACCENT }}
          />
        </View>
        <Text style={styles.muted}>
          Tap ✨: fixes the selection, or the whole box. Long press: Shorten, Friendlier, More formal, Translate,
          Restore original.
        </Text>
        {settings.bubbleEnabled && !serviceOn && (
          <>
            <Text style={styles.warning}>
              One more step: turn on “Text Fixer floating button” in Accessibility (Installed apps). Android asks
              because the button reads and replaces the text of the box you are typing in. It only sends text when you
              tap it.
            </Text>
            <Button label="Open Accessibility settings" onPress={() => TextFixer.openAccessibilitySettings()} />
          </>
        )}
        {settings.bubbleEnabled && serviceOn && <Text style={styles.ok}>On ✓</Text>}
      </Section>

      <Section title="Try it">
        <TextInput
          style={[styles.input, styles.multiline]}
          value={draft}
          onChangeText={setDraft}
          multiline
          placeholder="i has send the build yesterday"
          placeholderTextColor="#777"
        />
        <View style={styles.row}>
          <Button label="Fix" onPress={() => tryIt('fix')} disabled={!!working} small />
          <Button label="Shorten" onPress={() => tryIt('shorten')} disabled={!!working} small />
          <Button label="Translate" onPress={() => tryIt('translate')} disabled={!!working} small />
        </View>
        {working && <ActivityIndicator color={ACCENT} style={styles.spinner} />}
        {!!result && (
          <Text selectable style={styles.result}>
            {result}
          </Text>
        )}
      </Section>

      {!editingServer && (
        <Pressable
          onPress={() => {
            setStatus(null);
            setEditingServer(true);
          }}>
          <Text style={[styles.link, styles.centered]}>Server settings</Text>
        </Pressable>
      )}

      <Text style={styles.version}>
        {Updates.updateId ? `Update ${Updates.updateId.slice(0, 8)}` : 'Built-in version'}
        {Updates.channel ? ` · ${Updates.channel}` : ''}
      </Text>
    </ScrollView>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <View style={styles.section}>
      <Text style={styles.sectionTitle}>{title}</Text>
      {children}
    </View>
  );
}

function Label({ text }: { text: string }) {
  return <Text style={styles.label}>{text}</Text>;
}

function Button(props: { label: string; onPress: () => void; disabled?: boolean; small?: boolean }) {
  return (
    <Pressable
      onPress={props.onPress}
      disabled={props.disabled}
      style={({ pressed }) => [
        styles.button,
        props.small && styles.buttonSmall,
        (pressed || props.disabled) && styles.dimmed,
      ]}>
      <Text style={styles.buttonText}>{props.label}</Text>
    </Pressable>
  );
}

function Chips<T extends string>(props: { values: T[]; selected: string; onPick: (value: T) => void }) {
  return (
    <View style={styles.chips}>
      {props.values.map((value) => (
        <Pressable
          key={value}
          onPress={() => props.onPick(value)}
          style={[styles.chip, value === props.selected && styles.chipOn]}>
          <Text style={styles.chipText}>{value[0].toUpperCase() + value.slice(1)}</Text>
        </Pressable>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: '#1f1f2b' },
  content: { padding: 20, paddingTop: 56, gap: 16 },
  title: { color: 'white', fontSize: 26, fontWeight: '700' },
  text: { color: 'white', fontSize: 15, flexShrink: 1 },
  bold: { fontWeight: '700', color: 'white' },
  muted: { color: '#b4b4c8', fontSize: 14, lineHeight: 20 },
  section: { backgroundColor: '#2b2b3a', borderRadius: 12, padding: 14, gap: 8 },
  sectionTitle: { color: '#a9abff', fontSize: 13, fontWeight: '700', textTransform: 'uppercase' },
  label: { color: '#b4b4c8', fontSize: 13 },
  input: {
    backgroundColor: '#3b3b4f',
    color: 'white',
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 15,
  },
  multiline: { minHeight: 80, textAlignVertical: 'top' },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  button: { backgroundColor: ACCENT, borderRadius: 8, paddingVertical: 11, alignItems: 'center', marginTop: 4 },
  buttonSmall: { flex: 1 },
  buttonText: { color: 'white', fontWeight: '600', fontSize: 15 },
  dimmed: { opacity: 0.6 },
  spinner: { marginTop: 8 },
  status: { fontSize: 14 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: { backgroundColor: '#3b3b4f', borderRadius: 16, paddingHorizontal: 14, paddingVertical: 7 },
  chipOn: { backgroundColor: ACCENT },
  chipText: { color: 'white', fontSize: 14 },
  warning: { color: '#ffd27a', fontSize: 14, lineHeight: 20 },
  ok: { color: '#6fd08c', fontSize: 14 },
  result: { color: 'white', fontSize: 15, backgroundColor: '#23232f', borderRadius: 8, padding: 12, marginTop: 4 },
  link: { color: '#a9abff', fontSize: 14, paddingVertical: 4 },
  centered: { textAlign: 'center' },
  version: { color: '#777', fontSize: 12, textAlign: 'center', marginTop: 8 },
});
