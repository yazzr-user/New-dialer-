import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Check,
  Copy,
  Download,
  Eye,
  EyeOff,
  Film,
  Layers,
  Lock,
  Magnet,
  Pause,
  Play,
  Plus,
  Redo2,
  RotateCcw,
  SkipBack,
  Sliders,
  Trash2,
  Undo2,
  Unlock,
  Upload,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import {
  Contact,
  DialerConfig,
  EasingType,
  FontChoice,
  IconChoice,
  Keyframe,
  LayoutPreset,
  ScreenElement,
  ScreenId,
  ShapeType,
  SurfaceMode,
} from '../types/dialer';
import { createDefaultConfig, createLightPresetConfig, WALLPAPERS } from '../data/defaults';
import { LOGICAL_HEIGHT, LOGICAL_WIDTH, SharedScreenRenderer } from './SharedScreenRenderer';
import { downloadJsonFile } from '../engine/androidExport';
import { GlassButton, GlassSegmentedControl, GlassSlider, LiquidGlassSurface } from './GlassUI';

interface CustomiseCentreProps {
  config: DialerConfig;
  contacts: Contact[];
  presets: LayoutPreset[];
  onApplyConfig: (next: DialerConfig, toastMessage?: string) => void;
  onSavePreset: (name: string, cfg: DialerConfig) => void;
  onDeletePreset: (id: string) => void;
  onTestScreen: (screenId: ScreenId, contact: Contact) => void;
}

const FONT_OPTIONS: FontChoice[] = [
  'Plus Jakarta Sans',
  'DM Sans',
  'Outfit',
  'Playfair Display',
  'JetBrains Mono',
];

const ICON_OPTIONS: IconChoice[] = [
  'none',
  'phone',
  'phone-off',
  'mic',
  'mic-off',
  'volume-2',
  'bluetooth',
  'grid',
  'pause',
  'plus',
  'delete',
  'message',
  'video',
];

const EASING_OPTIONS: EasingType[] = ['linear', 'ease-out', 'ease-in-out', 'spring'];
const SHAPE_OPTIONS: ShapeType[] = ['circle', 'rounded', 'pill', 'square'];
const SURFACE_OPTIONS: Array<{ value: SurfaceMode; label: string }> = [
  { value: 'solid', label: 'Solid' },
  { value: 'frosted', label: 'Frosted' },
  { value: 'liquid_glass', label: 'Liquid' },
];

export function CustomiseCentre({
  config,
  contacts,
  presets,
  onApplyConfig,
  onSavePreset,
  onDeletePreset,
  onTestScreen,
}: CustomiseCentreProps) {
  const [draft, setDraft] = useState<DialerConfig>(() => structuredClone(config));
  const [past, setPast] = useState<DialerConfig[]>([]);
  const [future, setFuture] = useState<DialerConfig[]>([]);
  const [activeScreenId, setActiveScreenId] = useState<ScreenId>('incoming');
  const [selectedId, setSelectedId] = useState<string | null>('caller_photo');
  const [inspectorTab, setInspectorTab] = useState<'element' | 'screen' | 'presets'>('element');
  const [mobileSheet, setMobileSheet] = useState<'none' | 'layers' | 'inspector' | 'timeline'>('none');
  const [previewContactId, setPreviewContactId] = useState<string>(contacts[0]?.id || '');
  const [zoom, setZoom] = useState(0.7);
  const [snapEnabled, setSnapEnabled] = useState(true);
  const [snapGuides, setSnapGuides] = useState<{ x?: number | null; y?: number | null }>({});
  const [dirty, setDirty] = useState(false);

  // Timeline state
  const [playhead, setPlayhead] = useState(0.6);
  const [isPlaying, setIsPlaying] = useState(false);
  const [loopPlayback, setLoopPlayback] = useState(true);
  const [selectedKfId, setSelectedKfId] = useState<string | null>(null);
  const [presetInput, setPresetInput] = useState('');

  const timelineTrackRef = useRef<HTMLDivElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const wallpaperInputRef = useRef<HTMLInputElement>(null);

  // Responsive initial zoom for mobile vs desktop
  useEffect(() => {
    const calcZoom = () => {
      if (window.innerWidth < 1024) {
        setZoom(Math.min(0.68, Math.max(0.46, (window.innerWidth - 48) / LOGICAL_WIDTH)));
      } else {
        setZoom(Math.min(0.76, Math.max(0.56, (window.innerHeight - 360) / LOGICAL_HEIGHT)));
      }
    };
    calcZoom();
    window.addEventListener('resize', calcZoom);
    return () => window.removeEventListener('resize', calcZoom);
  }, []);

  useEffect(() => {
    setDraft(structuredClone(config));
    setDirty(false);
  }, [config]);

  const activeScreen = draft.screens[activeScreenId];
  const selectedElement = useMemo(
    () => activeScreen.elements.find((e) => e.id === selectedId) || null,
    [activeScreen.elements, selectedId]
  );
  const previewContact = useMemo(
    () => contacts.find((c) => c.id === previewContactId) || contacts[0] || null,
    [contacts, previewContactId]
  );
  const selectedKeyframe = useMemo(
    () => selectedElement?.keyframes.find((k) => k.id === selectedKfId) || null,
    [selectedElement, selectedKfId]
  );

  const commitDraft = useCallback(
    (updater: (prev: DialerConfig) => DialerConfig, recordHistory = true) => {
      setDraft((prev) => {
        if (recordHistory) {
          setPast((p) => [...p.slice(-29), prev]);
          setFuture([]);
        }
        const next = updater(structuredClone(prev));
        next.updatedAt = new Date().toISOString();
        setDirty(true);
        return next;
      });
    },
    []
  );

  const handleUndo = useCallback(() => {
    setPast((p) => {
      if (p.length === 0) return p;
      const previous = p[p.length - 1];
      setFuture((f) => [draft, ...f.slice(0, 29)]);
      setDraft(previous);
      setDirty(true);
      return p.slice(0, -1);
    });
  }, [draft]);

  const handleRedo = useCallback(() => {
    setFuture((f) => {
      if (f.length === 0) return f;
      const next = f[0];
      setPast((p) => [...p.slice(-29), draft]);
      setDraft(next);
      setDirty(true);
      return f.slice(1);
    });
  }, [draft]);

  const updateElement = (id: string, patch: Partial<ScreenElement>, recordHistory = true) => {
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === id);
      if (target) Object.assign(target, patch);
      return next;
    }, recordHistory);
  };

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (['INPUT', 'TEXTAREA', 'SELECT'].includes((e.target as HTMLElement)?.tagName)) return;
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') {
        e.preventDefault();
        if (e.shiftKey) handleRedo();
        else handleUndo();
        return;
      }
      if (!selectedId || !selectedElement || selectedElement.locked) return;
      const step = e.shiftKey ? 10 : 1;
      if (e.key === 'ArrowLeft') {
        e.preventDefault();
        updateElement(selectedId, { x: selectedElement.x - step });
      } else if (e.key === 'ArrowRight') {
        e.preventDefault();
        updateElement(selectedId, { x: selectedElement.x + step });
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        updateElement(selectedId, { y: selectedElement.y - step });
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        updateElement(selectedId, { y: selectedElement.y + step });
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  useEffect(() => {
    if (!isPlaying) return;
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const dt = (now - last) / 1000;
      last = now;
      setPlayhead((prev) => {
        const next = prev + dt;
        if (next >= activeScreen.duration) {
          if (loopPlayback) return 0;
          setIsPlaying(false);
          return activeScreen.duration;
        }
        return next;
      });
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [isPlaying, activeScreen.duration, loopPlayback]);

  // Drag Element with Magnetic Snap Guides
  const handleSelectAndDrag = (id: string, e: React.PointerEvent<HTMLDivElement>) => {
    setSelectedId(id);
    setInspectorTab('element');
    const el = activeScreen.elements.find((item) => item.id === id);
    if (!el || el.locked) return;

    const startClientX = e.clientX;
    const startClientY = e.clientY;
    const startX = el.x;
    const startY = el.y;
    const snapshot = structuredClone(draft);
    let moved = false;

    const onMove = (ev: PointerEvent) => {
      const dx = (ev.clientX - startClientX) / zoom;
      const dy = (ev.clientY - startClientY) / zoom;
      if (Math.abs(dx) > 1 || Math.abs(dy) > 1) moved = true;

      let nextX = Math.max(-40, Math.min(LOGICAL_WIDTH - 20, Math.round(startX + dx)));
      let nextY = Math.max(0, Math.min(LOGICAL_HEIGHT - 20, Math.round(startY + dy)));
      let guideX: number | null = null;
      let guideY: number | null = null;

      if (snapEnabled) {
        const centerX = nextX + el.width / 2;
        const centerY = nextY + el.height / 2;
        if (Math.abs(centerX - LOGICAL_WIDTH / 2) < 6) {
          nextX = Math.round(LOGICAL_WIDTH / 2 - el.width / 2);
          guideX = LOGICAL_WIDTH / 2;
        }
        if (Math.abs(centerY - LOGICAL_HEIGHT / 2) < 6) {
          nextY = Math.round(LOGICAL_HEIGHT / 2 - el.height / 2);
          guideY = LOGICAL_HEIGHT / 2;
        }
        for (const other of activeScreen.elements) {
          if (other.id === id || !other.visible) continue;
          const otherCx = other.x + other.width / 2;
          if (guideX === null && Math.abs(centerX - otherCx) < 5) {
            nextX = Math.round(otherCx - el.width / 2);
            guideX = otherCx;
          }
          if (guideY === null && Math.abs(nextY - other.y) < 5) {
            nextY = Math.round(other.y);
            guideY = other.y;
          }
        }
      }

      setSnapGuides({ x: guideX, y: guideY });
      setDraft((prev) => {
        const next = structuredClone(prev);
        const item = next.screens[activeScreenId].elements.find((i) => i.id === id);
        if (item) {
          item.x = nextX;
          item.y = nextY;
        }
        return next;
      });
    };

    const onUp = () => {
      setSnapGuides({});
      if (moved) {
        setPast((p) => [...p.slice(-29), snapshot]);
        setFuture([]);
        setDirty(true);
      }
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  const handleResizeStart = (
    id: string,
    corner: 'nw' | 'ne' | 'sw' | 'se',
    e: React.PointerEvent<HTMLDivElement>
  ) => {
    const el = activeScreen.elements.find((item) => item.id === id);
    if (!el || el.locked) return;
    const startClientX = e.clientX;
    const startClientY = e.clientY;
    const start = { x: el.x, y: el.y, w: el.width, h: el.height };
    const snapshot = structuredClone(draft);

    const onMove = (ev: PointerEvent) => {
      const dx = (ev.clientX - startClientX) / zoom;
      const dy = (ev.clientY - startClientY) / zoom;
      let { x, y, w, h } = start;

      if (corner.includes('e')) w = Math.max(24, Math.round(start.w + dx));
      if (corner.includes('s')) h = Math.max(24, Math.round(start.h + dy));
      if (corner.includes('w')) {
        const newW = Math.max(24, Math.round(start.w - dx));
        x = Math.round(start.x + (start.w - newW));
        w = newW;
      }
      if (corner.includes('n')) {
        const newH = Math.max(24, Math.round(start.h - dy));
        y = Math.round(start.y + (start.h - newH));
        h = newH;
      }

      setDraft((prev) => {
        const next = structuredClone(prev);
        const item = next.screens[activeScreenId].elements.find((i) => i.id === id);
        if (item) {
          item.x = x;
          item.y = y;
          item.width = w;
          item.height = h;
          if (item.shape === 'circle') item.borderRadius = Math.round(Math.min(w, h) / 2);
        }
        return next;
      });
    };

    const onUp = () => {
      setPast((p) => [...p.slice(-29), snapshot]);
      setFuture([]);
      setDirty(true);
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  const handleRotateStart = (id: string, e: React.PointerEvent<HTMLDivElement>) => {
    const el = activeScreen.elements.find((item) => item.id === id);
    if (!el || el.locked) return;
    const startX = e.clientX;
    const startRot = el.rotation;
    const snapshot = structuredClone(draft);

    const onMove = (ev: PointerEvent) => {
      const nextRot = Math.round((startRot + (ev.clientX - startX) * 0.8) % 360);
      setDraft((prev) => {
        const next = structuredClone(prev);
        const item = next.screens[activeScreenId].elements.find((i) => i.id === id);
        if (item) item.rotation = nextRot;
        return next;
      });
    };

    const onUp = () => {
      setPast((p) => [...p.slice(-29), snapshot]);
      setFuture([]);
      setDirty(true);
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  const handleDuplicateElement = () => {
    if (!selectedElement) return;
    const clone = structuredClone(selectedElement);
    clone.id = `${selectedElement.id}_copy_${Date.now().toString(36).slice(-3)}`;
    clone.label = `${selectedElement.label} Copy`;
    clone.x = Math.min(LOGICAL_WIDTH - 40, selectedElement.x + 14);
    clone.y = Math.min(LOGICAL_HEIGHT - 40, selectedElement.y + 14);
    clone.zIndex = Math.max(...activeScreen.elements.map((e) => e.zIndex)) + 1;
    commitDraft((next) => {
      next.screens[activeScreenId].elements.push(clone);
      return next;
    });
    setSelectedId(clone.id);
  };

  const handleDeleteElement = () => {
    if (!selectedElement) return;
    commitDraft((next) => {
      next.screens[activeScreenId].elements = next.screens[activeScreenId].elements.filter(
        (e) => e.id !== selectedElement.id
      );
      return next;
    });
    setSelectedId(null);
  };

  const handleReorder = (id: string, delta: number) => {
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === id);
      if (target) target.zIndex = Math.max(1, target.zIndex + delta);
      return next;
    });
  };

  const handleAddKeyframe = () => {
    if (!selectedElement) return;
    const kf: Keyframe = {
      id: `kf_${Date.now().toString(36)}`,
      time: Number(playhead.toFixed(2)),
      x: 0,
      y: 0,
      scale: 1,
      rotation: 0,
      opacity: 1,
      easing: 'spring',
    };
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === selectedElement.id);
      if (target) {
        target.keyframes.push(kf);
        target.keyframes.sort((a, b) => a.time - b.time);
      }
      return next;
    });
    setSelectedKfId(kf.id);
  };

  const handleUpdateKeyframe = (patch: Partial<Keyframe>) => {
    if (!selectedElement || !selectedKeyframe) return;
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === selectedElement.id);
      const kf = target?.keyframes.find((k) => k.id === selectedKeyframe.id);
      if (kf && target) {
        Object.assign(kf, patch);
        target.keyframes.sort((a, b) => a.time - b.time);
      }
      return next;
    });
  };

  const handleDuplicateKeyframe = () => {
    if (!selectedElement || !selectedKeyframe) return;
    const copy: Keyframe = {
      ...selectedKeyframe,
      id: `kf_${Date.now().toString(36)}`,
      time: Math.min(activeScreen.duration, Number((selectedKeyframe.time + 0.25).toFixed(2))),
    };
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === selectedElement.id);
      if (target) {
        target.keyframes.push(copy);
        target.keyframes.sort((a, b) => a.time - b.time);
      }
      return next;
    });
    setSelectedKfId(copy.id);
  };

  const handleDeleteKeyframe = () => {
    if (!selectedElement || !selectedKeyframe) return;
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === selectedElement.id);
      if (target) {
        target.keyframes = target.keyframes.filter((k) => k.id !== selectedKeyframe.id);
      }
      return next;
    });
    setSelectedKfId(null);
  };

  const handleScrub = (clientX: number) => {
    const rect = timelineTrackRef.current?.getBoundingClientRect();
    if (!rect) return;
    const pct = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width));
    setPlayhead(Number((pct * activeScreen.duration).toFixed(2)));
  };

  const handleScrubStart = (e: React.PointerEvent<HTMLDivElement>) => {
    setIsPlaying(false);
    handleScrub(e.clientX);
    const onMove = (ev: PointerEvent) => handleScrub(ev.clientX);
    const onUp = () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  const handleImportJson = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const parsed = JSON.parse(String(reader.result)) as DialerConfig;
        if (!parsed.screens || !parsed.screens.dialpad) return;
        commitDraft(() => parsed);
        onApplyConfig(parsed, 'Imported layout configuration.');
      } catch {
        // Invalid JSON ignored safely
      }
    };
    reader.readAsText(file);
  };

  const handleWallpaperUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      commitDraft((next) => {
        next.screens[activeScreenId].background.type = 'wallpaper';
        next.screens[activeScreenId].background.wallpaperUrl = String(reader.result);
        return next;
      });
    };
    reader.readAsDataURL(file);
  };

  const sortedLayers = useMemo(
    () => [...activeScreen.elements].sort((a, b) => b.zIndex - a.zIndex),
    [activeScreen.elements]
  );

  // Reusable Layers panel body (shared between desktop sidebar and mobile sheet!)
  const renderLayersContent = () => (
    <div className="flex flex-col h-full">
      <div className="px-3.5 py-2.5 border-b border-black/[0.06] dark:border-white/[0.08] flex items-center justify-between shrink-0">
        <div className="flex items-center gap-2 text-xs font-semibold text-zinc-800 dark:text-zinc-100">
          <Layers size={14} />
          Layers ({activeScreen.elements.length})
        </div>
        {selectedElement && (
          <div className="flex items-center gap-0.5">
            <button
              type="button"
              onClick={() => handleReorder(selectedElement.id, 1)}
              title="Bring Forward"
              className="w-7 h-7 rounded-lg hover:bg-black/[0.06] dark:hover:bg-white/[0.09] flex items-center justify-center"
            >
              <ArrowUp size={12} />
            </button>
            <button
              type="button"
              onClick={() => handleReorder(selectedElement.id, -1)}
              title="Send Backward"
              className="w-7 h-7 rounded-lg hover:bg-black/[0.06] dark:hover:bg-white/[0.09] flex items-center justify-center"
            >
              <ArrowDown size={12} />
            </button>
            <button
              type="button"
              onClick={handleDuplicateElement}
              title="Duplicate element"
              className="w-7 h-7 rounded-lg hover:bg-black/[0.06] dark:hover:bg-white/[0.09] flex items-center justify-center"
            >
              <Copy size={12} />
            </button>
            <button
              type="button"
              onClick={handleDeleteElement}
              title="Delete element"
              className="w-7 h-7 rounded-lg hover:bg-red-500/18 text-red-500 dark:text-red-400 flex items-center justify-center"
            >
              <Trash2 size={12} />
            </button>
          </div>
        )}
      </div>

      <div className="flex-1 overflow-y-auto p-2 space-y-1">
        {sortedLayers.map((el) => {
          const active = el.id === selectedId;
          return (
            <div
              key={el.id}
              onClick={() => {
                setSelectedId(el.id);
                setInspectorTab('element');
                setSelectedKfId(null);
              }}
              className={`flex items-center gap-2 px-3 py-2 rounded-xl text-xs cursor-pointer transition-colors ${
                active
                  ? 'lg-rim-edge lg-mat-tinted text-white font-medium'
                  : 'text-zinc-700 dark:text-zinc-300/85 hover:bg-black/[0.05] dark:hover:bg-white/[0.06]'
              }`}
            >
              <span className="truncate flex-1">{el.label}</span>
              {el.keyframes.length > 0 && (
                <span className={`text-[10px] font-mono tabular-nums ${active ? 'text-amber-200' : 'text-amber-500'}`}>
                  {el.keyframes.length}kf
                </span>
              )}
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  updateElement(el.id, { locked: !el.locked });
                }}
                aria-label={el.locked ? 'Unlock' : 'Lock'}
                className="p-0.5 opacity-80 hover:opacity-100"
              >
                {el.locked ? <Lock size={12} /> : <Unlock size={12} className="opacity-50" />}
              </button>
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  updateElement(el.id, { visible: !el.visible });
                }}
                aria-label={el.visible ? 'Hide' : 'Show'}
                className="p-0.5 opacity-80 hover:opacity-100"
              >
                {el.visible ? <Eye size={12} /> : <EyeOff size={12} className="text-red-300" />}
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );

  // Reusable Inspector content (shared between desktop sidebar and mobile sheet!)
  const renderInspectorContent = () => (
    <div className="flex flex-col h-full">
      <div className="p-2 border-b border-black/[0.06] dark:border-white/[0.08] shrink-0">
        <GlassSegmentedControl
          value={inspectorTab}
          onChange={setInspectorTab}
          options={[
            { value: 'element', label: 'Element' },
            { value: 'screen', label: 'Backdrop' },
            { value: 'presets', label: 'Presets' },
          ]}
          className="w-full"
        />
      </div>

      <div className="flex-1 overflow-y-auto p-3.5 space-y-4 text-xs">
        {inspectorTab === 'element' && (
          <>
            {!selectedElement ? (
              <div className="py-10 text-center text-zinc-500 dark:text-zinc-400">
                <Sliders size={20} className="mx-auto mb-2 opacity-40" />
                Tap any element on the phone canvas to edit it directly.
              </div>
            ) : (
              <>
                <div className="flex items-center justify-between">
                  <div>
                    <div className="font-semibold text-sm text-zinc-950 dark:text-white">
                      {selectedElement.label}
                    </div>
                    <div className="text-[11px] text-zinc-500 dark:text-zinc-400 capitalize">
                      {selectedElement.kind.replace('_', ' ')}
                    </div>
                  </div>
                  <GlassButton variant="clear" size="sm" onClick={handleDuplicateElement} className="h-7 px-2.5 text-[11px]">
                    Duplicate
                  </GlassButton>
                </div>

                {(selectedElement.kind === 'dial_key' ||
                  selectedElement.kind === 'button' ||
                  selectedElement.kind === 'status' ||
                  selectedElement.kind === 'label') && (
                  <div className="grid grid-cols-2 gap-2">
                    <label className="space-y-1">
                      <span className="text-zinc-500 dark:text-zinc-400">Label</span>
                      <input
                        type="text"
                        value={selectedElement.text || ''}
                        onChange={(e) => updateElement(selectedElement.id, { text: e.target.value })}
                        className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl text-xs text-zinc-950 dark:text-white"
                      />
                    </label>
                    {selectedElement.kind === 'dial_key' && (
                      <label className="space-y-1">
                        <span className="text-zinc-500 dark:text-zinc-400">Sub-letters</span>
                        <input
                          type="text"
                          value={selectedElement.subText || ''}
                          onChange={(e) => updateElement(selectedElement.id, { subText: e.target.value })}
                          className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl text-xs text-zinc-950 dark:text-white"
                        />
                      </label>
                    )}
                  </div>
                )}

                <div className="grid grid-cols-2 gap-2">
                  {([
                    { k: 'x', label: 'X (dp)' },
                    { k: 'y', label: 'Y (dp)' },
                    { k: 'width', label: 'Width' },
                    { k: 'height', label: 'Height' },
                  ] as const).map((f) => (
                    <label key={f.k} className="space-y-1">
                      <span className="text-zinc-500 dark:text-zinc-400">{f.label}</span>
                      <input
                        type="number"
                        value={Math.round(selectedElement[f.k])}
                        onChange={(e) =>
                          updateElement(selectedElement.id, {
                            [f.k]: Math.max(f.k === 'width' || f.k === 'height' ? 20 : -80, Number(e.target.value)),
                          })
                        }
                        className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl font-mono tabular-nums text-zinc-950 dark:text-white"
                      />
                    </label>
                  ))}
                </div>

                <div className="space-y-3">
                  <GlassSlider
                    label="Rotation"
                    value={selectedElement.rotation}
                    valueText={`${selectedElement.rotation}°`}
                    min={-180}
                    max={180}
                    onChange={(v) => updateElement(selectedElement.id, { rotation: v }, false)}
                  />
                  <GlassSlider
                    label="Opacity"
                    value={selectedElement.opacity}
                    valueText={`${Math.round(selectedElement.opacity * 100)}%`}
                    min={0.1}
                    max={1}
                    step={0.02}
                    onChange={(v) => updateElement(selectedElement.id, { opacity: v }, false)}
                  />
                </div>

                <div className="space-y-2.5 pt-3 border-t border-black/[0.06] dark:border-white/[0.08]">
                  <div className="text-zinc-500 dark:text-zinc-400 font-medium">Shape & Glass Material</div>
                  <GlassSegmentedControl
                    value={selectedElement.shape}
                    onChange={(sh) => updateElement(selectedElement.id, { shape: sh })}
                    options={SHAPE_OPTIONS.map((sh) => ({
                      value: sh,
                      label: sh.charAt(0).toUpperCase() + sh.slice(1),
                    }))}
                    className="w-full"
                  />
                  <GlassSegmentedControl
                    value={selectedElement.surfaceMode}
                    onChange={(sf) => updateElement(selectedElement.id, { surfaceMode: sf })}
                    options={SURFACE_OPTIONS}
                    className="w-full"
                  />
                  {selectedElement.shape === 'rounded' && (
                    <GlassSlider
                      label="Corner radius"
                      value={selectedElement.borderRadius}
                      valueText={`${selectedElement.borderRadius}dp`}
                      min={0}
                      max={60}
                      onChange={(v) => updateElement(selectedElement.id, { borderRadius: v }, false)}
                    />
                  )}
                </div>

                <div className="space-y-2.5 pt-3 border-t border-black/[0.06] dark:border-white/[0.08]">
                  <div className="text-zinc-500 dark:text-zinc-400 font-medium">Typography & Icon</div>
                  <select
                    value={selectedElement.fontFamily}
                    onChange={(e) =>
                      updateElement(selectedElement.id, { fontFamily: e.target.value as FontChoice })
                    }
                    className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl text-zinc-950 dark:text-white bg-transparent"
                  >
                    {FONT_OPTIONS.map((f) => (
                      <option key={f} value={f} className="bg-zinc-900 text-white">
                        {f}
                      </option>
                    ))}
                  </select>
                  <div className="grid grid-cols-2 gap-2">
                    <label className="space-y-1">
                      <span className="text-zinc-500 dark:text-zinc-400">Size</span>
                      <input
                        type="number"
                        min={9}
                        max={56}
                        value={selectedElement.fontSize}
                        onChange={(e) => updateElement(selectedElement.id, { fontSize: Number(e.target.value) })}
                        className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl font-mono tabular-nums text-zinc-950 dark:text-white"
                      />
                    </label>
                    {selectedElement.kind === 'button' && (
                      <label className="space-y-1">
                        <span className="text-zinc-500 dark:text-zinc-400">Icon</span>
                        <select
                          value={selectedElement.icon}
                          onChange={(e) =>
                            updateElement(selectedElement.id, { icon: e.target.value as IconChoice })
                          }
                          className="lg-mat-recessed w-full h-8 px-2.5 rounded-xl text-zinc-950 dark:text-white bg-transparent"
                        >
                          {ICON_OPTIONS.map((ic) => (
                            <option key={ic} value={ic} className="bg-zinc-900 text-white">
                              {ic}
                            </option>
                          ))}
                        </select>
                      </label>
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-2 pt-3 border-t border-black/[0.06] dark:border-white/[0.08]">
                  <label className="space-y-1">
                    <span className="text-zinc-500 dark:text-zinc-400">Fill tint</span>
                    <input
                      type="color"
                      value={selectedElement.backgroundColor.startsWith('#') ? selectedElement.backgroundColor : '#1e293b'}
                      onChange={(e) => updateElement(selectedElement.id, { backgroundColor: e.target.value })}
                      className="lg-mat-recessed w-full h-8 rounded-xl cursor-pointer"
                    />
                  </label>
                  <label className="space-y-1">
                    <span className="text-zinc-500 dark:text-zinc-400">Text / icon</span>
                    <input
                      type="color"
                      value={selectedElement.textColor.startsWith('#') ? selectedElement.textColor : '#ffffff'}
                      onChange={(e) => updateElement(selectedElement.id, { textColor: e.target.value })}
                      className="lg-mat-recessed w-full h-8 rounded-xl cursor-pointer"
                    />
                  </label>
                </div>

                <div className="pt-2">
                  <GlassButton
                    variant="danger"
                    size="sm"
                    onClick={handleDeleteElement}
                    className="w-full h-9 rounded-xl"
                  >
                    <Trash2 size={13} />
                    Delete Layer
                  </GlassButton>
                </div>
              </>
            )}
          </>
        )}

        {inspectorTab === 'screen' && (
          <div className="space-y-4">
            <div>
              <div className="text-zinc-500 dark:text-zinc-400 font-medium mb-2">Call Screen Wallpaper</div>
              <div className="grid grid-cols-3 gap-2">
                {WALLPAPERS.map((wp) => (
                  <button
                    key={wp.id}
                    type="button"
                    onClick={() =>
                      commitDraft((next) => {
                        next.screens[activeScreenId].background.type = wp.url ? 'wallpaper' : 'color';
                        next.screens[activeScreenId].background.wallpaperUrl = wp.url;
                        if (!wp.url) next.screens[activeScreenId].background.color = '#05080f';
                        return next;
                      })
                    }
                    className={`rounded-xl overflow-hidden transition-all ${
                      activeScreen.background.wallpaperUrl === wp.url
                        ? 'ring-2 ring-sky-400 scale-[1.02]'
                        : 'ring-1 ring-white/15 hover:ring-white/35'
                    }`}
                  >
                    <div className="h-16 bg-zinc-950">
                      {wp.url ? (
                        <img src={wp.url} alt={wp.name} className="w-full h-full object-cover" />
                      ) : (
                        <div className="w-full h-full bg-[#05080f]" />
                      )}
                    </div>
                    <div className="py-1 text-[10px] font-medium truncate px-1 bg-black/25 dark:bg-white/5">
                      {wp.name}
                    </div>
                  </button>
                ))}
              </div>
              <input ref={wallpaperInputRef} type="file" accept="image/*" className="hidden" onChange={handleWallpaperUpload} />
              <GlassButton
                variant="clear"
                size="sm"
                onClick={() => wallpaperInputRef.current?.click()}
                className="mt-3 w-full h-9 rounded-xl"
              >
                <Upload size={13} />
                Import Custom Wallpaper
              </GlassButton>
            </div>

            <GlassSlider
              label="Contrast scrim"
              value={activeScreen.background.scrimOpacity}
              valueText={`${Math.round(activeScreen.background.scrimOpacity * 100)}%`}
              min={0}
              max={0.9}
              step={0.02}
              onChange={(v) =>
                commitDraft((next) => {
                  next.screens[activeScreenId].background.scrimOpacity = v;
                  return next;
                }, false)
              }
            />
            <GlassSlider
              label="Wallpaper blur"
              value={activeScreen.background.blur}
              valueText={`${activeScreen.background.blur}px`}
              min={0}
              max={24}
              onChange={(v) =>
                commitDraft((next) => {
                  next.screens[activeScreenId].background.blur = v;
                  return next;
                }, false)
              }
            />
            <GlassSlider
              label="Timeline duration"
              value={activeScreen.duration}
              valueText={`${activeScreen.duration.toFixed(1)}s`}
              min={0.8}
              max={6}
              step={0.2}
              onChange={(v) =>
                commitDraft((next) => {
                  next.screens[activeScreenId].duration = v;
                  return next;
                })
              }
            />

            <GlassButton
              variant="clear"
              size="sm"
              onClick={() => {
                const fresh = createDefaultConfig().screens[activeScreenId];
                commitDraft((next) => {
                  next.screens[activeScreenId] = fresh;
                  return next;
                });
              }}
              className="w-full h-9 rounded-xl"
            >
              <RotateCcw size={13} />
              Reset This Screen
            </GlassButton>
          </div>
        )}

        {inspectorTab === 'presets' && (
          <div className="space-y-4">
            <div className="flex gap-2">
              <input
                type="text"
                placeholder="New preset name..."
                value={presetInput}
                onChange={(e) => setPresetInput(e.target.value)}
                className="lg-mat-recessed flex-1 h-9 px-3 rounded-xl text-xs text-zinc-950 dark:text-white placeholder:text-zinc-500"
              />
              <GlassButton
                variant="tinted"
                size="sm"
                onClick={() => {
                  if (!presetInput.trim()) return;
                  const named = { ...structuredClone(draft), presetName: presetInput.trim() };
                  onSavePreset(presetInput.trim(), named);
                  setDraft(named);
                  setPresetInput('');
                }}
                className="h-9 px-3 rounded-xl"
              >
                Save
              </GlassButton>
            </div>

            <div className="space-y-2">
              <div className="text-zinc-500 dark:text-zinc-400 font-medium">Built-in themes</div>
              <div className="grid grid-cols-2 gap-2">
                <GlassButton
                  variant="clear"
                  size="sm"
                  onClick={() => {
                    const cfg = createDefaultConfig();
                    commitDraft(() => cfg);
                    onApplyConfig(cfg, 'Restored Classic Liquid Glass.');
                  }}
                  className="h-9 rounded-xl"
                >
                  Alpine Dusk
                </GlassButton>
                <GlassButton
                  variant="clear"
                  size="sm"
                  onClick={() => {
                    const cfg = createLightPresetConfig();
                    commitDraft(() => cfg);
                    onApplyConfig(cfg, 'Applied Mist Glass Daylight.');
                  }}
                  className="h-9 rounded-xl"
                >
                  Mist Glass
                </GlassButton>
              </div>
            </div>

            <div className="space-y-2">
              <div className="text-zinc-500 dark:text-zinc-400 font-medium">Saved presets ({presets.length})</div>
              {presets.length === 0 ? (
                <div className="text-[11px] text-zinc-500 py-2">
                  Save your current layout as a reusable preset.
                </div>
              ) : (
                presets.map((p) => (
                  <div
                    key={p.id}
                    className="lg-mat-recessed flex items-center justify-between gap-2 p-2.5 rounded-xl"
                  >
                    <button
                      type="button"
                      onClick={() => {
                        const loaded = structuredClone(p.config);
                        commitDraft(() => loaded);
                        onApplyConfig(loaded, `Loaded preset "${p.name}".`);
                      }}
                      className="text-left min-w-0 flex-1"
                    >
                      <div className="font-medium truncate text-zinc-950 dark:text-white">{p.name}</div>
                      <div className="text-[10px] text-zinc-500">{p.createdAt}</div>
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeletePreset(p.id)}
                      className="p-1 text-zinc-400 hover:text-red-400"
                      aria-label="Delete preset"
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                ))
              )}
            </div>

            <div className="grid grid-cols-2 gap-2 pt-3 border-t border-black/[0.06] dark:border-white/[0.08]">
              <GlassButton
                variant="clear"
                size="sm"
                onClick={() => downloadJsonFile(`${draft.presetName.toLowerCase().replace(/\s+/g, '-')}.json`, draft)}
                className="h-9 rounded-xl"
              >
                <Download size={12} />
                Export JSON
              </GlassButton>
              <GlassButton
                variant="clear"
                size="sm"
                onClick={() => fileInputRef.current?.click()}
                className="h-9 rounded-xl"
              >
                <Upload size={12} />
                Import JSON
              </GlassButton>
              <input ref={fileInputRef} type="file" accept="application/json" className="hidden" onChange={handleImportJson} />
            </div>
          </div>
        )}
      </div>
    </div>
  );

  // Reusable Timeline & Keyframe Editor (shared between desktop dock and mobile sheet!)
  const renderTimelineContent = () => (
    <div className="flex flex-col h-full">
      <div className="flex flex-wrap items-center justify-between gap-2 px-3 py-2 border-b border-black/[0.06] dark:border-white/[0.08] shrink-0">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => {
              setIsPlaying(false);
              setPlayhead(0);
            }}
            aria-label="Restart timeline"
            className="w-7 h-7 rounded-lg hover:bg-black/[0.06] dark:hover:bg-white/[0.08] flex items-center justify-center"
          >
            <SkipBack size={13} />
          </button>
          <GlassButton
            variant="tinted"
            size="sm"
            onClick={() => setIsPlaying((p) => !p)}
            aria-label={isPlaying ? 'Pause' : 'Play'}
            className="h-7 px-3 rounded-lg"
          >
            {isPlaying ? <Pause size={12} /> : <Play size={12} />}
            {isPlaying ? 'Pause' : 'Play'}
          </GlassButton>
          <button
            type="button"
            onClick={() => setLoopPlayback((l) => !l)}
            className={`h-7 px-2.5 rounded-lg text-[11px] font-medium ${
              loopPlayback ? 'lg-mat-recessed text-zinc-950 dark:text-white' : 'text-zinc-500'
            }`}
          >
            Loop
          </button>
          <span className="text-[11px] font-mono tabular-nums text-zinc-500 dark:text-zinc-400 pl-1">
            {playhead.toFixed(2)}s / {activeScreen.duration.toFixed(2)}s
          </span>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          {selectedElement && (
            <GlassButton
              variant="clear"
              size="sm"
              onClick={handleAddKeyframe}
              className="h-7 px-2.5 rounded-lg text-[11px] text-amber-600 dark:text-amber-300"
            >
              <Plus size={12} />
              Keyframe ({playhead.toFixed(2)}s)
            </GlassButton>
          )}
          {selectedKeyframe && (
            <div className="flex items-center gap-1.5 text-[11px]">
              <span className="text-zinc-500">Scale</span>
              <input
                type="number"
                step={0.05}
                min={0.2}
                max={2.5}
                value={selectedKeyframe.scale}
                onChange={(e) => handleUpdateKeyframe({ scale: Number(e.target.value) })}
                className="lg-mat-recessed w-12 h-6 px-1.5 rounded-md font-mono tabular-nums"
              />
              <span className="text-zinc-500">ΔY</span>
              <input
                type="number"
                value={selectedKeyframe.y}
                onChange={(e) => handleUpdateKeyframe({ y: Number(e.target.value) })}
                className="lg-mat-recessed w-12 h-6 px-1.5 rounded-md font-mono tabular-nums"
              />
              <span className="text-zinc-500">α</span>
              <input
                type="number"
                step={0.1}
                min={0}
                max={1}
                value={selectedKeyframe.opacity}
                onChange={(e) => handleUpdateKeyframe({ opacity: Number(e.target.value) })}
                className="lg-mat-recessed w-12 h-6 px-1.5 rounded-md font-mono tabular-nums"
              />
              <select
                value={selectedKeyframe.easing}
                onChange={(e) => handleUpdateKeyframe({ easing: e.target.value as EasingType })}
                className="lg-mat-recessed h-6 px-1.5 rounded-md bg-transparent"
              >
                {EASING_OPTIONS.map((ea) => (
                  <option key={ea} value={ea} className="bg-zinc-900 text-white">
                    {ea}
                  </option>
                ))}
              </select>
              <button
                type="button"
                onClick={handleDuplicateKeyframe}
                title="Duplicate keyframe"
                className="w-6 h-6 rounded hover:bg-white/10 flex items-center justify-center"
              >
                <Copy size={11} />
              </button>
              <button
                type="button"
                onClick={handleDeleteKeyframe}
                title="Delete keyframe"
                className="w-6 h-6 rounded hover:bg-red-500/20 text-red-400 flex items-center justify-center"
              >
                <Trash2 size={11} />
              </button>
            </div>
          )}
        </div>
      </div>

      <div className="flex-1 min-h-0 flex overflow-hidden">
        <div className="w-28 sm:w-44 shrink-0 border-r border-black/[0.06] dark:border-white/[0.08] overflow-y-auto text-[11px]">
          <div className="h-6 px-2.5 flex items-center text-zinc-500 border-b border-black/[0.06] dark:border-white/[0.06]">
            Layer Track
          </div>
          {sortedLayers.map((el) => (
            <button
              key={el.id}
              type="button"
              onClick={() => {
                setSelectedId(el.id);
                setSelectedKfId(null);
              }}
              className={`w-full h-7 px-2.5 flex items-center text-left border-b border-black/[0.04] dark:border-white/[0.04] truncate ${
                selectedId === el.id
                  ? 'bg-sky-500/18 text-sky-700 dark:text-sky-200 font-medium'
                  : 'text-zinc-500 dark:text-zinc-400 hover:bg-white/[0.03]'
              }`}
            >
              <span className="truncate">{el.label}</span>
            </button>
          ))}
        </div>

        <div
          ref={timelineTrackRef}
          onPointerDown={handleScrubStart}
          className="flex-1 relative overflow-y-auto cursor-ew-resize select-none"
        >
          <div className="h-6 border-b border-black/[0.06] dark:border-white/[0.06] relative bg-black/[0.03] dark:bg-black/25">
            {[0, 0.25, 0.5, 0.75, 1].map((frac) => (
              <div
                key={frac}
                className="absolute top-0 bottom-0 flex items-center text-[10px] font-mono tabular-nums text-zinc-500 pl-1 border-l border-black/10 dark:border-white/10"
                style={{ left: `${frac * 100}%` }}
              >
                {(frac * activeScreen.duration).toFixed(1)}s
              </div>
            ))}
          </div>

          {sortedLayers.map((el) => (
            <div
              key={el.id}
              className={`h-7 relative border-b border-black/[0.04] dark:border-white/[0.04] ${
                selectedId === el.id ? 'bg-sky-500/[0.08]' : ''
              }`}
            >
              {el.keyframes.length >= 2 && (
                <div
                  className="absolute top-1/2 -translate-y-1/2 h-1.5 rounded-full bg-sky-400/30 pointer-events-none"
                  style={{
                    left: `${(Math.min(...el.keyframes.map((k) => k.time)) / activeScreen.duration) * 100}%`,
                    width: `${
                      ((Math.max(...el.keyframes.map((k) => k.time)) -
                        Math.min(...el.keyframes.map((k) => k.time))) /
                        activeScreen.duration) *
                      100
                    }%`,
                  }}
                />
              )}

              {el.keyframes.map((kf) => {
                const pct = Math.max(0, Math.min(100, (kf.time / activeScreen.duration) * 100));
                const active = selectedKfId === kf.id;
                return (
                  <button
                    key={kf.id}
                    type="button"
                    title={`${el.label} · ${kf.time.toFixed(2)}s · ${kf.easing}`}
                    onPointerDown={(e) => {
                      e.stopPropagation();
                      setSelectedId(el.id);
                      setSelectedKfId(kf.id);
                      setPlayhead(kf.time);
                    }}
                    className={`absolute top-1/2 -translate-x-1/2 -translate-y-1/2 w-3 h-3 rotate-45 border transition-transform ${
                      active
                        ? 'bg-sky-300 border-white scale-125 z-20'
                        : 'bg-amber-400 border-amber-950/60 hover:scale-125 z-10'
                    }`}
                    style={{ left: `${pct}%` }}
                  />
                );
              })}
            </div>
          ))}

          {/* Playhead */}
          <div
            className="absolute top-0 bottom-0 w-px bg-rose-500 pointer-events-none z-30"
            style={{ left: `${Math.max(0, Math.min(100, (playhead / activeScreen.duration) * 100))}%` }}
          >
            <div className="w-2.5 h-2.5 -ml-[4.5px] bg-rose-500 rounded-b-xs" />
          </div>
        </div>
      </div>
    </div>
  );

  return (
    <div className="flex flex-col h-[calc(100dvh-146px)] lg:h-[calc(100vh-76px)] min-h-[600px] px-2.5 sm:px-4 pt-2 pb-2 gap-2.5 overflow-hidden">
      {/* Compact Floating Liquid Glass Studio Toolbar */}
      <LiquidGlassSurface
        variant="frosted"
        cornerRadius={20}
        lowPerformanceMode={draft.lowPerformanceMode}
        themeMode={draft.themeMode}
        className="px-2.5 py-2 shrink-0"
      >
        <div className="flex flex-wrap items-center justify-between gap-2">
          <GlassSegmentedControl
            value={activeScreenId}
            onChange={(sid) => {
              setActiveScreenId(sid);
              const first = draft.screens[sid].elements[0];
              setSelectedId(first?.id || null);
              setSelectedKfId(null);
              setPlayhead(draft.screens[sid].duration * 0.4);
              setIsPlaying(false);
            }}
            options={[
              { value: 'dialpad', label: 'Dialpad' },
              { value: 'incoming', label: 'Incoming' },
              { value: 'outgoing', label: 'Outgoing' },
              { value: 'ongoing', label: 'Ongoing' },
            ]}
          />

          <div className="flex items-center gap-1.5 flex-wrap">
            <button
              type="button"
              onClick={handleUndo}
              disabled={past.length === 0}
              title="Undo (Ctrl+Z)"
              className="w-8 h-8 rounded-xl flex items-center justify-center hover:bg-black/[0.06] dark:hover:bg-white/[0.09] disabled:opacity-30"
            >
              <Undo2 size={14} />
            </button>
            <button
              type="button"
              onClick={handleRedo}
              disabled={future.length === 0}
              title="Redo (Ctrl+Shift+Z)"
              className="w-8 h-8 rounded-xl flex items-center justify-center hover:bg-black/[0.06] dark:hover:bg-white/[0.09] disabled:opacity-30"
            >
              <Redo2 size={14} />
            </button>
            <button
              type="button"
              onClick={() => setSnapEnabled((s) => !s)}
              title="Toggle magnetic snap guides"
              className={`h-8 px-2.5 rounded-xl text-xs font-medium flex items-center gap-1 ${
                snapEnabled ? 'lg-mat-tinted text-white' : 'text-zinc-500 hover:bg-white/[0.06]'
              }`}
            >
              <Magnet size={13} />
              <span className="hidden sm:inline">Snap</span>
            </button>

            <div className="hidden sm:flex items-center gap-0.5 px-1">
              <button
                type="button"
                onClick={() => setZoom((z) => Math.max(0.42, Number((z - 0.08).toFixed(2))))}
                aria-label="Zoom out"
                className="w-7 h-7 rounded-lg flex items-center justify-center hover:bg-white/[0.08]"
              >
                <ZoomOut size={14} />
              </button>
              <span className="w-10 text-center text-[11px] font-mono tabular-nums text-zinc-600 dark:text-zinc-300">
                {Math.round(zoom * 100)}%
              </span>
              <button
                type="button"
                onClick={() => setZoom((z) => Math.min(1.15, Number((z + 0.08).toFixed(2))))}
                aria-label="Zoom in"
                className="w-7 h-7 rounded-lg flex items-center justify-center hover:bg-white/[0.08]"
              >
                <ZoomIn size={14} />
              </button>
            </div>

            <GlassButton
              variant="clear"
              size="sm"
              onClick={() => previewContact && onTestScreen(activeScreenId, previewContact)}
              className="h-8 px-3 rounded-xl"
            >
              Preview
            </GlassButton>
            <GlassButton
              variant={dirty ? 'tinted' : 'success'}
              size="sm"
              onClick={() => {
                onApplyConfig(draft, `Applied "${draft.presetName}" to live dialer.`);
                setDirty(false);
              }}
              className="h-8 px-3.5 rounded-xl"
            >
              <Check size={14} />
              {dirty ? 'Save & Apply' : 'Applied'}
            </GlassButton>
          </div>
        </div>
      </LiquidGlassSurface>

      {/* Main 3-Column Glass Studio */}
      <div className="flex-1 min-h-0 flex gap-2.5 overflow-hidden relative">
        {/* Desktop Left Layers Panel */}
        <LiquidGlassSurface
          variant="frosted"
          cornerRadius={22}
          lowPerformanceMode={draft.lowPerformanceMode}
          themeMode={draft.themeMode}
          className="hidden lg:flex lg:flex-col w-64 shrink-0 overflow-hidden"
        >
          {renderLayersContent()}
        </LiquidGlassSurface>

        {/* Center Full-Screen Canvas */}
        <main
          className="lg-mat-recessed flex-1 min-w-0 min-h-0 rounded-3xl flex flex-col items-center justify-center relative overflow-auto p-3 sm:p-4"
          onPointerDown={() => setSelectedId(null)}
          onWheel={(e) => {
            if (e.ctrlKey || e.metaKey) {
              e.preventDefault();
              setZoom((z) => Math.max(0.42, Math.min(1.15, Number((z - e.deltaY * 0.001).toFixed(2)))));
            }
          }}
        >
          <div
            className="mb-2.5 flex items-center gap-2 text-[11px] text-zinc-600 dark:text-zinc-300/80"
            onPointerDown={(e) => e.stopPropagation()}
          >
            <span>Test caller:</span>
            <select
              value={previewContactId}
              onChange={(e) => setPreviewContactId(e.target.value)}
              className="lg-mat-clear h-7 px-2.5 rounded-lg text-[11px] text-zinc-950 dark:text-white bg-transparent border border-white/15"
            >
              {contacts.map((c) => (
                <option key={c.id} value={c.id} className="bg-zinc-900 text-white">
                  {c.name}
                </option>
              ))}
            </select>
            <span aria-hidden="true" className="hidden sm:inline">·</span>
            <span className="hidden sm:inline font-mono tabular-nums">RMX3241 · 360×800 dp</span>
          </div>

          <div
            className="lg-rim-edge p-1 rounded-[42px] shadow-[0_26px_74px_rgba(0,0,0,0.5)] shrink-0"
            style={{
              background:
                draft.themeMode === 'light'
                  ? 'linear-gradient(155deg, rgba(255,255,255,0.75), rgba(203,213,225,0.5))'
                  : 'linear-gradient(155deg, rgba(255,255,255,0.18), rgba(15,23,42,0.5))',
            }}
          >
            <div
              className="relative rounded-[38px] overflow-hidden"
              style={{
                width: LOGICAL_WIDTH * zoom,
                height: LOGICAL_HEIGHT * zoom,
              }}
            >
              <div
                style={{
                  width: LOGICAL_WIDTH,
                  height: LOGICAL_HEIGHT,
                  transform: `scale(${zoom})`,
                  transformOrigin: 'top left',
                }}
              >
                <SharedScreenRenderer
                  screen={activeScreen}
                  themeMode={draft.themeMode}
                  lowPerformanceMode={draft.lowPerformanceMode}
                  timeSec={playhead}
                  animateEnabled={true}
                  contact={previewContact}
                  editorMode={true}
                  selectedElementId={selectedId}
                  onSelectElement={handleSelectAndDrag}
                  onResizeStart={handleResizeStart}
                  onRotateStart={handleRotateStart}
                  snapGuides={snapGuides}
                />
              </div>
            </div>
          </div>
        </main>

        {/* Desktop Right Properties Inspector */}
        <LiquidGlassSurface
          variant="frosted"
          cornerRadius={22}
          lowPerformanceMode={draft.lowPerformanceMode}
          themeMode={draft.themeMode}
          className="hidden lg:flex lg:flex-col w-80 shrink-0 overflow-hidden"
        >
          {renderInspectorContent()}
        </LiquidGlassSurface>

        {/* Mobile Floating Tool Sheet Drawer (CapCut-style on small screens!) */}
        {mobileSheet !== 'none' && (
          <div className="lg:hidden absolute inset-x-0 bottom-0 z-40 max-h-[68%] flex flex-col lg-sheet-enter">
            <LiquidGlassSurface
              variant="elevated"
              cornerRadius={26}
              lowPerformanceMode={draft.lowPerformanceMode}
              themeMode={draft.themeMode}
              className="flex flex-col h-full overflow-hidden"
            >
              <div className="flex items-center justify-between px-4 py-2 border-b border-white/10 shrink-0">
                <span className="text-xs font-semibold capitalize">{mobileSheet}</span>
                <button
                  type="button"
                  onClick={() => setMobileSheet('none')}
                  aria-label="Close panel"
                  className="w-7 h-7 rounded-full hover:bg-white/10 flex items-center justify-center"
                >
                  <X size={15} />
                </button>
              </div>
              <div className="flex-1 min-h-[240px] max-h-[340px] overflow-hidden">
                {mobileSheet === 'layers' && renderLayersContent()}
                {mobileSheet === 'inspector' && renderInspectorContent()}
                {mobileSheet === 'timeline' && renderTimelineContent()}
              </div>
            </LiquidGlassSurface>
          </div>
        )}
      </div>

      {/* Mobile Compact Bottom Studio Switcher */}
      <div className="lg:hidden flex items-center gap-2 shrink-0">
        {([
          { id: 'layers', label: 'Layers', icon: Layers },
          { id: 'inspector', label: 'Edit', icon: Sliders },
          { id: 'timeline', label: 'Animate', icon: Film },
        ] as const).map((tool) => {
          const Icon = tool.icon;
          const open = mobileSheet === tool.id;
          return (
            <GlassButton
              key={tool.id}
              variant={open ? 'tinted' : 'frosted'}
              size="md"
              onClick={() => setMobileSheet(open ? 'none' : tool.id)}
              className="flex-1 h-10 rounded-2xl"
            >
              <Icon size={15} />
              {tool.label}
            </GlassButton>
          );
        })}
      </div>

      {/* Desktop Bottom Keyframe Animation Timeline */}
      <LiquidGlassSurface
        variant="frosted"
        cornerRadius={22}
        lowPerformanceMode={draft.lowPerformanceMode}
        themeMode={draft.themeMode}
        className="hidden lg:flex lg:flex-col h-44 shrink-0 overflow-hidden"
      >
        {renderTimelineContent()}
      </LiquidGlassSurface>
    </div>
  );
}
