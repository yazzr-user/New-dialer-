import {
  Bluetooth,
  Delete,
  Grid3X3,
  MessageSquare,
  Mic,
  MicOff,
  Pause,
  Phone,
  PhoneOff,
  Plus,
  Video,
  Volume2,
} from 'lucide-react';
import { IconChoice } from '../types/dialer';

interface ElementIconProps {
  icon: IconChoice;
  size?: number;
  color?: string;
  strokeWidth?: number;
}

export function ElementIcon({ icon, size = 24, color, strokeWidth = 2 }: ElementIconProps) {
  const props = { size, style: color ? { color } : undefined, strokeWidth };
  switch (icon) {
    case 'phone':
      return <Phone {...props} />;
    case 'phone-off':
      return <PhoneOff {...props} />;
    case 'mic':
      return <Mic {...props} />;
    case 'mic-off':
      return <MicOff {...props} />;
    case 'volume-2':
      return <Volume2 {...props} />;
    case 'bluetooth':
      return <Bluetooth {...props} />;
    case 'grid':
      return <Grid3X3 {...props} />;
    case 'pause':
      return <Pause {...props} />;
    case 'plus':
      return <Plus {...props} />;
    case 'delete':
      return <Delete {...props} />;
    case 'video':
      return <Video {...props} />;
    case 'message':
      return <MessageSquare {...props} />;
    default:
      return null;
  }
}
