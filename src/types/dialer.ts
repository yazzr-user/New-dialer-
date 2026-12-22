export type ScreenId = 'dialpad' | 'incoming' | 'outgoing' | 'ongoing';

export type ElementKind =
  | 'photo'
  | 'name'
  | 'number'
  | 'status'
  | 'duration'
  | 'button'
  | 'dial_key'
  | 'display'
  | 'label';

export type SurfaceMode = 'solid' | 'frosted' | 'liquid_glass';

export type EasingType = 'linear' | 'ease-out' | 'ease-in-out' | 'spring';

export type ShapeType = 'circle' | 'rounded' | 'square' | 'pill';

export type FontChoice =
  | 'Plus Jakarta Sans'
  | 'DM Sans'
  | 'Outfit'
  | 'Playfair Display'
  | 'JetBrains Mono';

export type IconChoice =
  | 'phone'
  | 'phone-off'
  | 'mic'
  | 'mic-off'
  | 'volume-2'
  | 'bluetooth'
  | 'grid'
  | 'pause'
  | 'plus'
  | 'delete'
  | 'video'
  | 'message'
  | 'none';

export interface Keyframe {
  id: string;
  time: number; // seconds, 0..duration
  x: number; // offset delta in dp relative to base x
  y: number; // offset delta in dp relative to base y
  scale: number; // multiplier 0.2..3
  rotation: number; // degree delta
  opacity: number; // 0..1 multiplier
  easing: EasingType;
  color?: string;
}

export interface ScreenElement {
  id: string;
  label: string;
  kind: ElementKind;
  x: number; // logical dp center-left top coordinate inside 360x800 frame
  y: number;
  width: number;
  height: number;
  rotation: number;
  opacity: number;
  zIndex: number;
  visible: boolean;
  locked: boolean;
  shape: ShapeType;
  borderRadius: number;
  padding: number;
  backgroundColor: string;
  textColor: string;
  subTextColor: string;
  borderColor: string;
  borderWidth: number;
  surfaceMode: SurfaceMode;
  fontFamily: FontChoice;
  fontSize: number;
  subFontSize: number;
  fontWeight: 400 | 500 | 600 | 700;
  textAlign: 'left' | 'center' | 'right';
  text?: string;
  subText?: string;
  icon: IconChoice;
  pressedColor?: string;
  dialValue?: string;
  keyframes: Keyframe[];
}

export interface ScreenBackground {
  type: 'wallpaper' | 'color' | 'gradient';
  wallpaperUrl: string;
  color: string;
  gradientFrom: string;
  gradientTo: string;
  scrimOpacity: number;
  blur: number;
}

export interface ScreenConfig {
  id: ScreenId;
  title: string;
  duration: number; // timeline duration in seconds
  background: ScreenBackground;
  elements: ScreenElement[];
}

export interface DialerConfig {
  version: number;
  presetName: string;
  updatedAt: string;
  themeMode: 'dark' | 'light';
  lowPerformanceMode: boolean;
  presentationMode: 'fullscreen' | 'dynamic_island';
  deviceAspect: '9:20' | '9:19.5' | '9:16';
  screens: Record<ScreenId, ScreenConfig>;
}

export interface Contact {
  id: string;
  name: string;
  number: string;
  label: string;
  company: string;
  favorite: boolean;
  avatarUrl: string;
  initials: string;
  accent: string;
}

export type CallDirection = 'incoming' | 'outgoing' | 'missed';

export interface CallRecord {
  id: string;
  contactId?: string;
  name: string;
  number: string;
  direction: CallDirection;
  timestamp: string;
  durationSec: number;
  simUsed: 'sim1' | 'sim2';
  entryPoint: string;
}

export type SimId = 'sim1' | 'sim2';
export type SimPolicy = 'sim1' | 'sim2' | 'ask';

export interface SimSlot {
  id: SimId;
  slotNumber: 1 | 2;
  carrier: string;
  label: string;
  number: string;
  accountHandle: string;
  available: boolean;
  network: string;
  signalStrength: number; // 0..4
}

export interface CallRouteLog {
  id: string;
  timestamp: string;
  destinationNumber: string;
  destinationName: string;
  entryPoint:
    | 'Dialpad'
    | 'Contacts'
    | 'Recent Calls'
    | 'Missed Callback'
    | 'Notification Action'
    | 'Favorites'
    | 'Emergency';
  configuredPolicy: SimPolicy;
  incomingSim?: SimId;
  resolvedSim?: SimId | 'emergency';
  accountHandle?: string;
  status: 'routed' | 'blocked_unavailable' | 'prompted' | 'emergency_bypass';
  reason: string;
}

export interface LayoutPreset {
  id: string;
  name: string;
  createdAt: string;
  config: DialerConfig;
}
