import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Check,
  Copy,
  Download,
  Eye,
  EyeOff,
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
  { value: 'liquid_glass', label: 'Liquid Glass' },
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
  // Working draft state (with full undo/redo stack!)
  const [draft, setDraft] = useState<DialerConfig>(() => structuredClone(config));
  const [past, setPast] = useState<DialerConfig[]>([]);
  const [future, setFuture] = useState<DialerConfig[]>([]);
  const [activeScreenId, setActiveScreenId] = useState<ScreenId>('incoming');
  const [selectedId, setSelectedId] = useState<string | null>('caller_photo');
  const [inspectorTab, setInspectorTab] = useState<'element' | 'screen' | 'presets'>('element');
  const [previewContactId, setPreviewContactId] = useState<string>(contacts[0]?.id || '');
  const [zoom, setZoom] = useState(0.76);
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

  // Sync draft when parent config changes externally (e.g. theme switch)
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

  // Push history helper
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

  // Keyboard shortcuts: Undo/Redo + Arrow Nudge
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

  // Timeline playback loop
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

  const updateElement = (id: string, patch: Partial<ScreenElement>, recordHistory = true) => {
    commitDraft((next) => {
      const target = next.screens[activeScreenId].elements.find((e) => e.id === id);
      if (target) Object.assign(target, patch);
      return next;
    }, recordHistory);
  };

  // Direct Canvas Gesture Arbitration: Drag Element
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
        // Snap against siblings horizontally/vertically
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

  // Direct Canvas Corner Resize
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
          if (item.shape === 'circle') {
            item.borderRadius = Math.round(Math.min(w, h) / 2);
          }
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

  // Direct Canvas Rotation Handle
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

  // Keyframe helpers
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

  // Timeline scrubbing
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

  // Import JSON config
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

  // Custom wallpaper image upload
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

  return (
    <div className="flex flex-col h-[calc(100vh-61px)] min-h-[700px] bg-zinc-100 dark:bg-[#070a10] text-zinc-900 dark:text-zinc-100 overflow-hidden">
      {/* Top Studio Toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-3 sm:px-4 py-2 bg-white dark:bg-[#0d131d] border-b border-zinc-200 dark:border-zinc-800/90 shrink-0">
        {/* Screen Selector */}
        <div className="flex items-center gap-1 p-0.5 rounded-lg bg-zinc-100 dark:bg-zinc-900 overflow-x-auto">
          {(['dialpad', 'incoming', 'outgoing', 'ongoing'] as ScreenId[]).map((sid) => (
            <button
              key={sid}
              type="button"
              onClick={() => {
                setActiveScreenId(sid);
                const first = draft.screens[sid].elements[0];
                setSelectedId(first?.id || null);
                setSelectedKfId(null);
                setPlayhead(draft.screens[sid].duration * 0.4);
                setIsPlaying(false);
              }}
              className={`px-3 py-1.5 rounded-md text-xs font-medium capitalize transition-colors whitespace-nowrap shrink-0 ${
                activeScreenId === sid
                  ? 'bg-white dark:bg-zinc-800 text-zinc-900 dark:text-zinc-50 shadow-sm'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              {sid === 'dialpad' ? 'Dialpad' : `${sid} call`}
            </button>
          ))}
        </div>

        {/* Editing Tools */}
        <div className="flex items-center gap-1.5 flex-wrap">
          <button
            type="button"
            onClick={handleUndo}
            disabled={past.length === 0}
            title="Undo (Ctrl+Z)"
            className="w-8 h-8 rounded-md flex items-center justify-center hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-35"
          >
            <Undo2 size={15} />
          </button>
          <button
            type="button"
            onClick={handleRedo}
            disabled={future.length === 0}
            title="Redo (Ctrl+Shift+Z)"
            className="w-8 h-8 rounded-md flex items-center justify-center hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-35"
          >
            <Redo2 size={15} />
          </button>
          <div className="w-px h-5 bg-zinc-200 dark:bg-zinc-800 mx-0.5" />
          <button
            type="button"
            onClick={() => setSnapEnabled((s) => !s)}
            title="Toggle magnetic snap guides"
            className={`h-8 px-2.5 rounded-md text-xs font-medium flex items-center gap-1.5 ${
              snapEnabled
                ? 'bg-sky-500/15 text-sky-600 dark:text-sky-400'
                : 'text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-800'
            }`}
          >
            <Magnet size={13} />
            Snap
          </button>
          <div className="hidden sm:flex items-center gap-1 px-1">
            <button
              type="button"
              onClick={() => setZoom((z) => Math.max(0.45, Number((z - 0.1).toFixed(2))))}
              aria-label="Zoom out"
              className="w-7 h-7 rounded flex items-center justify-center hover:bg-zinc-100 dark:hover:bg-zinc-800"
            >
              <ZoomOut size={14} />
            </button>
            <span className="w-10 text-center text-[11px] font-mono tabular-nums text-zinc-500">
              {Math.round(zoom * 100)}%
            </span>
            <button
              type="button"
              onClick={() => setZoom((z) => Math.min(1.25, Number((z + 0.1).toFixed(2))))}
              aria-label="Zoom in"
              className="w-7 h-7 rounded flex items-center justify-center hover:bg-zinc-100 dark:hover:bg-zinc-800"
            >
              <ZoomIn size={14} />
            </button>
          </div>
          <div className="w-px h-5 bg-zinc-200 dark:bg-zinc-800 mx-0.5 hidden sm:block" />
          <button
            type="button"
            onClick={() => previewContact && onTestScreen(activeScreenId, previewContact)}
            className="h-8 px-3 rounded-md border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium whitespace-nowrap shrink-0"
          >
            Live Preview
          </button>
          <button
            type="button"
            onClick={() => {
              onApplyConfig(draft, `Applied "${draft.presetName}" to live dialer.`);
              setDirty(false);
            }}
            className={`h-8 px-3.5 rounded-md text-xs font-semibold flex items-center gap-1.5 transition-colors whitespace-nowrap shrink-0 ${
              dirty
                ? 'bg-sky-600 hover:bg-sky-500 text-white'
                : 'bg-emerald-600/90 hover:bg-emerald-600 text-white'
            }`}
          >
            <Check size={14} />
            {dirty ? 'Save & Apply' : 'Applied'}
          </button>
        </div>
      </div>

      {/* Main 3-Column Studio Body */}
      <div className="flex-1 min-h-0 flex flex-col lg:flex-row overflow-hidden">
        {/* Left: Layers Panel */}
        <aside className="hidden lg:flex w-64 shrink-0 flex-col bg-white dark:bg-[#0d131d] border-r border-zinc-200 dark:border-zinc-800/90">
          <div className="px-3.5 py-2.5 border-b border-zinc-200 dark:border-zinc-800 flex items-center justify-between">
            <div className="flex items-center gap-2 text-xs font-semibold text-zinc-700 dark:text-zinc-200">
              <Layers size={14} />
              Layers ({activeScreen.elements.length})
            </div>
            {selectedElement && (
              <div className="flex items-center gap-0.5">
                <button
                  type="button"
                  onClick={() => handleReorder(selectedElement.id, 1)}
                  title="Bring Forward"
                  className="w-6 h-6 rounded hover:bg-zinc-100 dark:hover:bg-zinc-800 flex items-center justify-center"
                >
                  <ArrowUp size={12} />
                </button>
                <button
                  type="button"
                  onClick={() => handleReorder(selectedElement.id, -1)}
                  title="Send Backward"
                  className="w-6 h-6 rounded hover:bg-zinc-100 dark:hover:bg-zinc-800 flex items-center justify-center"
                >
                  <ArrowDown size={12} />
                </button>
                <button
                  type="button"
                  onClick={handleDuplicateElement}
                  title="Duplicate element"
                  className="w-6 h-6 rounded hover:bg-zinc-100 dark:hover:bg-zinc-800 flex items-center justify-center"
                >
                  <Copy size={12} />
                </button>
                <button
                  type="button"
                  onClick={handleDeleteElement}
                  title="Delete element"
                  className="w-6 h-6 rounded hover:bg-red-500/15 text-red-500 flex items-center justify-center"
                >
                  <Trash2 size={12} />
                </button>
              </div>
            )}
          </div>

          <div className="flex-1 overflow-y-auto p-1.5 space-y-0.5">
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
                  className={`flex items-center gap-2 px-2.5 py-2 rounded-lg text-xs cursor-pointer transition-colors ${
                    active
                      ? 'bg-sky-500/15 text-sky-700 dark:text-sky-300 font-medium'
                      : 'text-zinc-600 dark:text-zinc-400 hover:bg-zinc-100 dark:hover:bg-zinc-800/70'
                  }`}
                >
                  <span className="truncate flex-1">{el.label}</span>
                  {el.keyframes.length > 0 && (
                    <span className="text-[10px] font-mono tabular-nums text-amber-500">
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
                    className="p-0.5 text-zinc-400 hover:text-zinc-200"
                  >
                    {el.locked ? <Lock size={12} /> : <Unlock size={12} className="opacity-40" />}
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      updateElement(el.id, { visible: !el.visible });
                    }}
                    aria-label={el.visible ? 'Hide' : 'Show'}
                    className="p-0.5 text-zinc-400 hover:text-zinc-200"
                  >
                    {el.visible ? <Eye size={12} /> : <EyeOff size={12} className="text-red-400" />}
                  </button>
                </div>
              );
            })}
          </div>
        </aside>

        {/* Center: Full-Screen Interactive Phone Canvas */}
        <main
          className="flex-1 min-w-0 min-h-0 flex flex-col items-center justify-center relative overflow-auto p-4 bg-zinc-200/70 dark:bg-[#06090e]"
          onPointerDown={() => setSelectedId(null)}
          onWheel={(e) => {
            if (e.ctrlKey || e.metaKey) {
              e.preventDefault();
              setZoom((z) => Math.max(0.45, Math.min(1.25, Number((z - e.deltaY * 0.001).toFixed(2)))));
            }
          }}
        >
          {/* Floating Contact Stress-Test Switcher above canvas */}
          <div
            className="mb-3 flex items-center gap-2 text-xs text-zinc-600 dark:text-zinc-400"
            onPointerDown={(e) => e.stopPropagation()}
          >
            <span>Test caller:</span>
            <select
              value={previewContactId}
              onChange={(e) => setPreviewContactId(e.target.value)}
              className="h-7 px-2 rounded-md bg-white dark:bg-[#111824] border border-zinc-300 dark:border-zinc-700 text-xs text-zinc-900 dark:text-zinc-100"
            >
              {contacts.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            <span aria-hidden="true">·</span>
            <span className="font-mono tabular-nums">RMX3241 · 360×800 dp</span>
          </div>

          <div
            className="relative rounded-[40px] overflow-hidden shadow-[0_24px_70px_rgba(0,0,0,0.45)] ring-1 ring-black/15 dark:ring-white/15 shrink-0"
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
        </main>

        {/* Right: Contextual Properties Inspector */}
        <aside className="w-full lg:w-80 shrink-0 flex flex-col bg-white dark:bg-[#0d131d] border-t lg:border-t-0 lg:border-l border-zinc-200 dark:border-zinc-800/90 max-h-[300px] lg:max-h-none">
          <div className="flex items-center border-b border-zinc-200 dark:border-zinc-800 shrink-0">
            {([
              { id: 'element', label: 'Element' },
              { id: 'screen', label: 'Background' },
              { id: 'presets', label: 'Presets' },
            ] as const).map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setInspectorTab(tab.id)}
                className={`flex-1 py-2.5 text-xs font-medium transition-colors border-b-2 ${
                  inspectorTab === tab.id
                    ? 'border-sky-500 text-sky-600 dark:text-sky-400'
                    : 'border-transparent text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <div className="flex-1 overflow-y-auto p-3.5 space-y-4 text-xs">
            {inspectorTab === 'element' && (
              <>
                {!selectedElement ? (
                  <div className="py-10 text-center text-zinc-500">
                    <Sliders size={20} className="mx-auto mb-2 opacity-40" />
                    Tap any element on the phone canvas to edit its properties directly.
                  </div>
                ) : (
                  <>
                    <div className="flex items-center justify-between">
                      <div>
                        <div className="font-semibold text-sm text-zinc-900 dark:text-zinc-50">
                          {selectedElement.label}
                        </div>
                        <div className="text-[11px] text-zinc-500 capitalize">
                          {selectedElement.kind.replace('_', ' ')}
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={handleDuplicateElement}
                        className="h-7 px-2 rounded bg-zinc-100 dark:bg-zinc-800 hover:bg-zinc-200 dark:hover:bg-zinc-700 text-[11px] font-medium"
                      >
                        Duplicate
                      </button>
                    </div>

                    {/* Text / Subtext */}
                    {(selectedElement.kind === 'dial_key' ||
                      selectedElement.kind === 'button' ||
                      selectedElement.kind === 'status' ||
                      selectedElement.kind === 'label') && (
                      <div className="grid grid-cols-2 gap-2">
                        <label className="space-y-1">
                          <span className="text-zinc-500">Label</span>
                          <input
                            type="text"
                            value={selectedElement.text || ''}
                            onChange={(e) => updateElement(selectedElement.id, { text: e.target.value })}
                            className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700 text-xs"
                          />
                        </label>
                        {selectedElement.kind === 'dial_key' && (
                          <label className="space-y-1">
                            <span className="text-zinc-500">Sub-letters</span>
                            <input
                              type="text"
                              value={selectedElement.subText || ''}
                              onChange={(e) => updateElement(selectedElement.id, { subText: e.target.value })}
                              className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700 text-xs"
                            />
                          </label>
                        )}
                      </div>
                    )}

                    {/* Geometry */}
                    <div className="grid grid-cols-2 gap-2">
                      {([
                        { k: 'x', label: 'X (dp)' },
                        { k: 'y', label: 'Y (dp)' },
                        { k: 'width', label: 'Width' },
                        { k: 'height', label: 'Height' },
                      ] as const).map((f) => (
                        <label key={f.k} className="space-y-1">
                          <span className="text-zinc-500">{f.label}</span>
                          <input
                            type="number"
                            value={Math.round(selectedElement[f.k])}
                            onChange={(e) =>
                              updateElement(selectedElement.id, {
                                [f.k]: Math.max(f.k === 'width' || f.k === 'height' ? 20 : -80, Number(e.target.value)),
                              })
                            }
                            className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700 font-mono tabular-nums"
                          />
                        </label>
                      ))}
                    </div>

                    {/* Rotation & Opacity */}
                    <div className="space-y-2.5">
                      <label className="block space-y-1">
                        <div className="flex justify-between">
                          <span className="text-zinc-500">Rotation</span>
                          <span className="font-mono tabular-nums">{selectedElement.rotation}°</span>
                        </div>
                        <input
                          type="range"
                          min={-180}
                          max={180}
                          value={selectedElement.rotation}
                          onChange={(e) => updateElement(selectedElement.id, { rotation: Number(e.target.value) }, false)}
                          className="w-full accent-sky-500"
                        />
                      </label>
                      <label className="block space-y-1">
                        <div className="flex justify-between">
                          <span className="text-zinc-500">Opacity</span>
                          <span className="font-mono tabular-nums">{Math.round(selectedElement.opacity * 100)}%</span>
                        </div>
                        <input
                          type="range"
                          min={0.1}
                          max={1}
                          step={0.02}
                          value={selectedElement.opacity}
                          onChange={(e) => updateElement(selectedElement.id, { opacity: Number(e.target.value) }, false)}
                          className="w-full accent-sky-500"
                        />
                      </label>
                    </div>

                    {/* Shape & Surface */}
                    <div className="space-y-2 pt-2 border-t border-zinc-200 dark:border-zinc-800">
                      <div className="text-zinc-500 font-medium">Shape & Material</div>
                      <div className="grid grid-cols-4 gap-1">
                        {SHAPE_OPTIONS.map((sh) => (
                          <button
                            key={sh}
                            type="button"
                            onClick={() => updateElement(selectedElement.id, { shape: sh })}
                            className={`h-7 rounded capitalize text-[11px] font-medium border ${
                              selectedElement.shape === sh
                                ? 'bg-sky-500/15 border-sky-500 text-sky-600 dark:text-sky-300'
                                : 'border-zinc-200 dark:border-zinc-700 text-zinc-500'
                            }`}
                          >
                            {sh}
                          </button>
                        ))}
                      </div>
                      <div className="grid grid-cols-3 gap-1">
                        {SURFACE_OPTIONS.map((sf) => (
                          <button
                            key={sf.value}
                            type="button"
                            onClick={() => updateElement(selectedElement.id, { surfaceMode: sf.value })}
                            className={`h-7 rounded text-[11px] font-medium border ${
                              selectedElement.surfaceMode === sf.value
                                ? 'bg-sky-500/15 border-sky-500 text-sky-600 dark:text-sky-300'
                                : 'border-zinc-200 dark:border-zinc-700 text-zinc-500'
                            }`}
                          >
                            {sf.label}
                          </button>
                        ))}
                      </div>
                      {selectedElement.shape === 'rounded' && (
                        <label className="block space-y-1">
                          <div className="flex justify-between">
                            <span className="text-zinc-500">Corner radius</span>
                            <span className="font-mono tabular-nums">{selectedElement.borderRadius}dp</span>
                          </div>
                          <input
                            type="range"
                            min={0}
                            max={60}
                            value={selectedElement.borderRadius}
                            onChange={(e) => updateElement(selectedElement.id, { borderRadius: Number(e.target.value) }, false)}
                            className="w-full accent-sky-500"
                          />
                        </label>
                      )}
                    </div>

                    {/* Typography */}
                    <div className="space-y-2 pt-2 border-t border-zinc-200 dark:border-zinc-800">
                      <div className="text-zinc-500 font-medium">Typography & Icon</div>
                      <select
                        value={selectedElement.fontFamily}
                        onChange={(e) =>
                          updateElement(selectedElement.id, { fontFamily: e.target.value as FontChoice })
                        }
                        className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700"
                      >
                        {FONT_OPTIONS.map((f) => (
                          <option key={f} value={f}>
                            {f}
                          </option>
                        ))}
                      </select>
                      <div className="grid grid-cols-2 gap-2">
                        <label className="space-y-1">
                          <span className="text-zinc-500">Font size</span>
                          <input
                            type="number"
                            min={9}
                            max={56}
                            value={selectedElement.fontSize}
                            onChange={(e) => updateElement(selectedElement.id, { fontSize: Number(e.target.value) })}
                            className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700 font-mono tabular-nums"
                          />
                        </label>
                        {selectedElement.kind === 'button' && (
                          <label className="space-y-1">
                            <span className="text-zinc-500">Icon</span>
                            <select
                              value={selectedElement.icon}
                              onChange={(e) =>
                                updateElement(selectedElement.id, { icon: e.target.value as IconChoice })
                              }
                              className="w-full h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700"
                            >
                              {ICON_OPTIONS.map((ic) => (
                                <option key={ic} value={ic}>
                                  {ic}
                                </option>
                              ))}
                            </select>
                          </label>
                        )}
                      </div>
                    </div>

                    {/* Colours */}
                    <div className="grid grid-cols-2 gap-2 pt-2 border-t border-zinc-200 dark:border-zinc-800">
                      <label className="space-y-1">
                        <span className="text-zinc-500">Fill color</span>
                        <input
                          type="color"
                          value={
                            selectedElement.backgroundColor.startsWith('#')
                              ? selectedElement.backgroundColor
                              : '#1e293b'
                          }
                          onChange={(e) =>
                            updateElement(selectedElement.id, { backgroundColor: e.target.value })
                          }
                          className="w-full h-8 rounded bg-transparent border border-zinc-200 dark:border-zinc-700 cursor-pointer"
                        />
                      </label>
                      <label className="space-y-1">
                        <span className="text-zinc-500">Text / icon</span>
                        <input
                          type="color"
                          value={
                            selectedElement.textColor.startsWith('#')
                              ? selectedElement.textColor
                              : '#ffffff'
                          }
                          onChange={(e) => updateElement(selectedElement.id, { textColor: e.target.value })}
                          className="w-full h-8 rounded bg-transparent border border-zinc-200 dark:border-zinc-700 cursor-pointer"
                        />
                      </label>
                    </div>

                    {/* Reset / Delete */}
                    <div className="flex items-center gap-2 pt-2 border-t border-zinc-200 dark:border-zinc-800">
                      <button
                        type="button"
                        onClick={handleDeleteElement}
                        className="flex-1 h-8 rounded border border-red-500/30 text-red-500 hover:bg-red-500/10 text-xs font-medium"
                      >
                        Delete Layer
                      </button>
                    </div>
                  </>
                )}
              </>
            )}

            {inspectorTab === 'screen' && (
              <div className="space-y-4">
                <div>
                  <div className="text-zinc-500 font-medium mb-2">Wallpaper</div>
                  <div className="grid grid-cols-3 gap-2">
                    {WALLPAPERS.map((wp) => (
                      <button
                        key={wp.id}
                        type="button"
                        onClick={() =>
                          commitDraft((next) => {
                            next.screens[activeScreenId].background.type = wp.url ? 'wallpaper' : 'color';
                            next.screens[activeScreenId].background.wallpaperUrl = wp.url;
                            if (!wp.url) next.screens[activeScreenId].background.color = '#070b12';
                            return next;
                          })
                        }
                        className={`rounded-lg overflow-hidden border text-center transition-colors ${
                          activeScreen.background.wallpaperUrl === wp.url
                            ? 'border-sky-500 ring-1 ring-sky-500'
                            : 'border-zinc-200 dark:border-zinc-700'
                        }`}
                      >
                        <div className="h-16 bg-zinc-900">
                          {wp.url ? (
                            <img src={wp.url} alt={wp.name} className="w-full h-full object-cover" />
                          ) : (
                            <div className="w-full h-full bg-[#070b12]" />
                          )}
                        </div>
                        <div className="py-1 text-[10px] font-medium truncate px-1">{wp.name}</div>
                      </button>
                    ))}
                  </div>
                  <input
                    ref={wallpaperInputRef}
                    type="file"
                    accept="image/*"
                    className="hidden"
                    onChange={handleWallpaperUpload}
                  />
                  <button
                    type="button"
                    onClick={() => wallpaperInputRef.current?.click()}
                    className="mt-2.5 w-full h-8 rounded-md border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium flex items-center justify-center gap-1.5"
                  >
                    <Upload size={13} />
                    Import Custom Wallpaper
                  </button>
                </div>

                <label className="block space-y-1">
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Contrast scrim</span>
                    <span className="font-mono tabular-nums">
                      {Math.round(activeScreen.background.scrimOpacity * 100)}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={0.9}
                    step={0.02}
                    value={activeScreen.background.scrimOpacity}
                    onChange={(e) =>
                      commitDraft((next) => {
                        next.screens[activeScreenId].background.scrimOpacity = Number(e.target.value);
                        return next;
                      }, false)
                    }
                    className="w-full accent-sky-500"
                  />
                </label>

                <label className="block space-y-1">
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Wallpaper blur</span>
                    <span className="font-mono tabular-nums">{activeScreen.background.blur}px</span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={24}
                    step={1}
                    value={activeScreen.background.blur}
                    onChange={(e) =>
                      commitDraft((next) => {
                        next.screens[activeScreenId].background.blur = Number(e.target.value);
                        return next;
                      }, false)
                    }
                    className="w-full accent-sky-500"
                  />
                </label>

                <label className="block space-y-1">
                  <div className="flex justify-between">
                    <span className="text-zinc-500">Timeline duration</span>
                    <span className="font-mono tabular-nums">{activeScreen.duration.toFixed(1)}s</span>
                  </div>
                  <input
                    type="range"
                    min={0.8}
                    max={6}
                    step={0.2}
                    value={activeScreen.duration}
                    onChange={(e) =>
                      commitDraft((next) => {
                        next.screens[activeScreenId].duration = Number(e.target.value);
                        return next;
                      })
                    }
                    className="w-full accent-sky-500"
                  />
                </label>

                <button
                  type="button"
                  onClick={() => {
                    const fresh = createDefaultConfig().screens[activeScreenId];
                    commitDraft((next) => {
                      next.screens[activeScreenId] = fresh;
                      return next;
                    });
                  }}
                  className="w-full h-8 rounded-md border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium flex items-center justify-center gap-1.5"
                >
                  <RotateCcw size={13} />
                  Reset This Screen
                </button>
              </div>
            )}

            {inspectorTab === 'presets' && (
              <div className="space-y-4">
                <div className="flex gap-1.5">
                  <input
                    type="text"
                    placeholder="New preset name..."
                    value={presetInput}
                    onChange={(e) => setPresetInput(e.target.value)}
                    className="flex-1 h-8 px-2 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-700 text-xs"
                  />
                  <button
                    type="button"
                    onClick={() => {
                      if (!presetInput.trim()) return;
                      const named = { ...structuredClone(draft), presetName: presetInput.trim() };
                      onSavePreset(presetInput.trim(), named);
                      setDraft(named);
                      setPresetInput('');
                    }}
                    className="h-8 px-3 rounded bg-sky-600 hover:bg-sky-500 text-white text-xs font-medium"
                  >
                    Save
                  </button>
                </div>

                <div className="space-y-1.5">
                  <div className="text-zinc-500 font-medium">Built-in themes</div>
                  <div className="grid grid-cols-2 gap-1.5">
                    <button
                      type="button"
                      onClick={() => {
                        const cfg = createDefaultConfig();
                        commitDraft(() => cfg);
                        onApplyConfig(cfg, 'Restored Classic Liquid Glass.');
                      }}
                      className="h-9 rounded-lg border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium"
                    >
                      Alpine Dusk
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        const cfg = createLightPresetConfig();
                        commitDraft(() => cfg);
                        onApplyConfig(cfg, 'Applied Mist Glass Daylight.');
                      }}
                      className="h-9 rounded-lg border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium"
                    >
                      Mist Glass
                    </button>
                  </div>
                </div>

                <div className="space-y-1.5">
                  <div className="text-zinc-500 font-medium">Saved presets ({presets.length})</div>
                  {presets.length === 0 ? (
                    <div className="text-[11px] text-zinc-500 py-3">
                      Save your current configuration as a reusable preset.
                    </div>
                  ) : (
                    presets.map((p) => (
                      <div
                        key={p.id}
                        className="flex items-center justify-between gap-2 p-2 rounded-lg bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-800"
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
                          <div className="font-medium truncate">{p.name}</div>
                          <div className="text-[10px] text-zinc-500">{p.createdAt}</div>
                        </button>
                        <button
                          type="button"
                          onClick={() => onDeletePreset(p.id)}
                          className="p-1 text-zinc-400 hover:text-red-500"
                          aria-label="Delete preset"
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    ))
                  )}
                </div>

                <div className="grid grid-cols-2 gap-1.5 pt-2 border-t border-zinc-200 dark:border-zinc-800">
                  <button
                    type="button"
                    onClick={() => downloadJsonFile(`${draft.presetName.toLowerCase().replace(/\s+/g, '-')}.json`, draft)}
                    className="h-8 rounded border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium flex items-center justify-center gap-1.5"
                  >
                    <Download size={12} />
                    Export JSON
                  </button>
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="h-8 rounded border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium flex items-center justify-center gap-1.5"
                  >
                    <Upload size={12} />
                    Import JSON
                  </button>
                  <input ref={fileInputRef} type="file" accept="application/json" className="hidden" onChange={handleImportJson} />
                </div>
              </div>
            )}
          </div>
        </aside>
      </div>

      {/* Bottom: Real Animation Timeline & Keyframe Editor */}
      <section className="h-44 sm:h-48 shrink-0 bg-white dark:bg-[#0b1018] border-t border-zinc-200 dark:border-zinc-800 flex flex-col">
        {/* Timeline Controls Row */}
        <div className="flex flex-wrap items-center justify-between gap-2 px-3 sm:px-4 py-1.5 border-b border-zinc-200 dark:border-zinc-800/80">
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => {
                setIsPlaying(false);
                setPlayhead(0);
              }}
              aria-label="Restart timeline"
              className="w-7 h-7 rounded hover:bg-zinc-100 dark:hover:bg-zinc-800 flex items-center justify-center"
            >
              <SkipBack size={13} />
            </button>
            <button
              type="button"
              onClick={() => setIsPlaying((p) => !p)}
              aria-label={isPlaying ? 'Pause' : 'Play'}
              className="h-7 px-3 rounded-md bg-sky-600 hover:bg-sky-500 text-white text-xs font-medium flex items-center gap-1.5"
            >
              {isPlaying ? <Pause size={12} /> : <Play size={12} />}
              {isPlaying ? 'Pause' : 'Play'}
            </button>
            <button
              type="button"
              onClick={() => setLoopPlayback((l) => !l)}
              className={`h-7 px-2 rounded text-[11px] font-medium ${
                loopPlayback ? 'bg-zinc-200 dark:bg-zinc-800 text-zinc-900 dark:text-zinc-100' : 'text-zinc-500'
              }`}
            >
              Loop
            </button>
            <span className="text-xs font-mono tabular-nums text-zinc-500 dark:text-zinc-400">
              {playhead.toFixed(2)}s / {activeScreen.duration.toFixed(2)}s
            </span>
          </div>

          <div className="flex items-center gap-2 flex-wrap">
            {selectedElement && (
              <button
                type="button"
                onClick={handleAddKeyframe}
                className="h-7 px-2.5 rounded bg-amber-500/15 hover:bg-amber-500/25 text-amber-600 dark:text-amber-300 text-[11px] font-medium flex items-center gap-1"
              >
                <Plus size={12} />
                Keyframe at {playhead.toFixed(2)}s
              </button>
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
                  className="w-12 h-6 px-1 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-300 dark:border-zinc-700 font-mono tabular-nums"
                />
                <span className="text-zinc-500">ΔY</span>
                <input
                  type="number"
                  value={selectedKeyframe.y}
                  onChange={(e) => handleUpdateKeyframe({ y: Number(e.target.value) })}
                  className="w-12 h-6 px-1 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-300 dark:border-zinc-700 font-mono tabular-nums"
                />
                <span className="text-zinc-500">α</span>
                <input
                  type="number"
                  step={0.1}
                  min={0}
                  max={1}
                  value={selectedKeyframe.opacity}
                  onChange={(e) => handleUpdateKeyframe({ opacity: Number(e.target.value) })}
                  className="w-12 h-6 px-1 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-300 dark:border-zinc-700 font-mono tabular-nums"
                />
                <select
                  value={selectedKeyframe.easing}
                  onChange={(e) => handleUpdateKeyframe({ easing: e.target.value as EasingType })}
                  className="h-6 px-1.5 rounded bg-zinc-100 dark:bg-zinc-900 border border-zinc-300 dark:border-zinc-700"
                >
                  {EASING_OPTIONS.map((ea) => (
                    <option key={ea} value={ea}>
                      {ea}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  onClick={handleDuplicateKeyframe}
                  title="Duplicate keyframe"
                  className="w-6 h-6 rounded hover:bg-zinc-200 dark:hover:bg-zinc-800 flex items-center justify-center"
                >
                  <Copy size={11} />
                </button>
                <button
                  type="button"
                  onClick={handleDeleteKeyframe}
                  title="Delete keyframe"
                  className="w-6 h-6 rounded hover:bg-red-500/15 text-red-500 flex items-center justify-center"
                >
                  <Trash2 size={11} />
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Tracks + Draggable Playhead */}
        <div className="flex-1 min-h-0 flex overflow-hidden">
          <div className="w-32 sm:w-44 shrink-0 border-r border-zinc-200 dark:border-zinc-800/80 overflow-y-auto text-[11px]">
            <div className="h-6 px-2.5 flex items-center text-zinc-400 border-b border-zinc-200 dark:border-zinc-800/60">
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
                className={`w-full h-7 px-2.5 flex items-center justify-between text-left border-b border-zinc-100 dark:border-zinc-800/40 truncate ${
                  selectedId === el.id
                    ? 'bg-sky-500/12 text-sky-600 dark:text-sky-300 font-medium'
                    : 'text-zinc-500 hover:bg-zinc-50 dark:hover:bg-white/[0.02]'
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
            {/* Ruler */}
            <div className="h-6 border-b border-zinc-200 dark:border-zinc-800/60 relative bg-zinc-50 dark:bg-zinc-950/60">
              {[0, 0.25, 0.5, 0.75, 1].map((frac) => (
                <div
                  key={frac}
                  className="absolute top-0 bottom-0 flex items-center text-[10px] font-mono tabular-nums text-zinc-400 pl-1 border-l border-zinc-300/60 dark:border-zinc-700/60"
                  style={{ left: `${frac * 100}%` }}
                >
                  {(frac * activeScreen.duration).toFixed(1)}s
                </div>
              ))}
            </div>

            {/* Keyframe diamonds per layer */}
            {sortedLayers.map((el) => (
              <div
                key={el.id}
                className={`h-7 relative border-b border-zinc-100 dark:border-zinc-800/40 ${
                  selectedId === el.id ? 'bg-sky-500/[0.06]' : ''
                }`}
              >
                {/* Duration span bar when keyframes exist */}
                {el.keyframes.length >= 2 && (
                  <div
                    className="absolute top-1/2 -translate-y-1/2 h-1.5 rounded-full bg-sky-500/25 pointer-events-none"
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
                          ? 'bg-sky-400 border-white scale-125 z-20'
                          : 'bg-amber-400 border-amber-900/50 hover:scale-125 z-10'
                      }`}
                      style={{ left: `${pct}%` }}
                    />
                  );
                })}
              </div>
            ))}

            {/* Vertical Playhead Line */}
            <div
              className="absolute top-0 bottom-0 w-px bg-red-500 pointer-events-none z-30"
              style={{ left: `${Math.max(0, Math.min(100, (playhead / activeScreen.duration) * 100))}%` }}
            >
              <div className="w-2.5 h-2.5 -ml-[4.5px] bg-red-500 rounded-b-xs" />
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
