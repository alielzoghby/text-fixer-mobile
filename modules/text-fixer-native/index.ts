import { requireNativeModule } from 'expo';

export type Settings = {
  baseUrl: string;
  hasApiKey: boolean;
  tone: 'professional' | 'friendly' | 'casual' | 'formal';
  translateTo: string;
  bubbleEnabled: boolean;
};

export type SettingsChange = Partial<Omit<Settings, 'hasApiKey'>> & { apiKey?: string };

export type Action = 'fix' | 'shorten' | 'formal' | 'friendlier' | 'arabic' | 'translate';

type NativeModule = {
  getSettings(): Settings;
  saveSettings(values: SettingsChange): Settings;
  isBubbleServiceOn(): boolean;
  openAccessibilitySettings(): void;
  checkServer(): Promise<string>;
  fixText(text: string, action: Action): Promise<string>;
};

export default requireNativeModule<NativeModule>('TextFixerNative');
