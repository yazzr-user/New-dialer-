/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useEffect, useMemo, useState } from 'react';
import { AlertCircle, Clock, Grid3X3, Shield, SlidersHorizontal, Users, X } from 'lucide-react';
import {
  CallRecord,
  CallRouteLog,
  Contact,
  DialerConfig,
  LayoutPreset,
  ScreenId,
  SimId,
  SimPolicy,
  SimSlot,
} from './types/dialer';
import {
  createDefaultConfig,
  INITIAL_BUG_CHECKLIST,
  INITIAL_CALL_RECORDS,
  INITIAL_CONTACTS,
  INITIAL_SIMS,
} from './data/defaults';
import { resolveOutgoingRoute } from './engine/simRouter';
import { DialerView } from './components/DialerView';
import { ContactsView } from './components/ContactsView';
import { RecentsView } from './components/RecentsView';
import { CustomiseCentre } from './components/CustomiseCentre';
import { SimSystemView } from './components/SimSystemView';
import { LiveCallOverlay } from './components/LiveCallOverlay';
import { DynamicIslandCall } from './components/DynamicIslandCall';
import { ActiveCallControlsState } from './components/SharedScreenRenderer';

type NavTab = 'dialer' | 'contacts' | 'recents' | 'customise' | 'system';

const STORAGE_KEYS = {
  config: 'dialer2_config_v2',
  presets: 'dialer2_presets_v2',
  simPolicy: 'dialer2_sim_policy_v2',
  contacts: 'dialer2_contacts_v2',
  records: 'dialer2_records_v2',
  logs: 'dialer2_route_logs_v2',
  checklist: 'dialer2_checklist_v2',
};

function loadJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

interface ActiveCallState {
  phase: 'incoming' | 'outgoing' | 'ongoing';
  surface: 'fullscreen' | 'dynamic_island';
  contact: Contact | null;
  number: string;
  sim: SimSlot | null;
  entryPoint: CallRouteLog['entryPoint'];
  durationSec: number;
  controls: ActiveCallControlsState;
}

interface PendingSimPrompt {
  number: string;
  name: string;
  entryPoint: CallRouteLog['entryPoint'];
  contact?: Contact;
  incomingSim?: SimId;
}

export default function App() {
  const [activeTab, setActiveTab] = useState<NavTab>('dialer');

  const [config, setConfig] = useState<DialerConfig>(() => loadJson(STORAGE_KEYS.config, createDefaultConfig()));
  const [presets, setPresets] = useState<LayoutPreset[]>(() => loadJson(STORAGE_KEYS.presets, []));
  const [sims, setSims] = useState<SimSlot[]>(INITIAL_SIMS);
  const [simPolicy, setSimPolicy] = useState<SimPolicy>(() => loadJson(STORAGE_KEYS.simPolicy, 'sim2'));
  const [contacts, setContacts] = useState<Contact[]>(() => loadJson(STORAGE_KEYS.contacts, INITIAL_CONTACTS));
  const [records, setRecords] = useState<CallRecord[]>(() => loadJson(STORAGE_KEYS.records, INITIAL_CALL_RECORDS));
  const [routeLogs, setRouteLogs] = useState<CallRouteLog[]>(() => loadJson(STORAGE_KEYS.logs, []));
  const [checklist, setChecklist] = useState(() => loadJson(STORAGE_KEYS.checklist, INITIAL_BUG_CHECKLIST));

  const [activeCall, setActiveCall] = useState<ActiveCallState | null>(null);
  const [pendingPrompt, setPendingPrompt] = useState<PendingSimPrompt | null>(null);
  const [routeError, setRouteError] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  // Persist all user state locally
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEYS.config, JSON.stringify(config));
    } catch {
      // Ignore quota exceeded
    }
  }, [config]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.presets, JSON.stringify(presets));
  }, [presets]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.simPolicy, JSON.stringify(simPolicy));
  }, [simPolicy]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.contacts, JSON.stringify(contacts));
  }, [contacts]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.records, JSON.stringify(records));
  }, [records]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.logs, JSON.stringify(routeLogs));
  }, [routeLogs]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.checklist, JSON.stringify(checklist));
  }, [checklist]);

  // Sync Tailwind v4 class-based dark mode with config.themeMode
  useEffect(() => {
    const root = document.documentElement;
    if (config.themeMode === 'dark') root.classList.add('dark');
    else root.classList.remove('dark');
  }, [config.themeMode]);

  // Live call timer for ongoing calls & automatic outgoing->ongoing transition
  useEffect(() => {
    if (!activeCall) return;
    if (activeCall.phase === 'outgoing') {
      const timer = window.setTimeout(() => {
        setActiveCall((prev) => (prev && prev.phase === 'outgoing' ? { ...prev, phase: 'ongoing' } : prev));
      }, 2200);
      return () => window.clearTimeout(timer);
    }
    if (activeCall.phase === 'ongoing') {
      const interval = window.setInterval(() => {
        setActiveCall((prev) => (prev && prev.phase === 'ongoing' ? { ...prev, durationSec: prev.durationSec + 1 } : prev));
      }, 1000);
      return () => window.clearInterval(interval);
    }
  }, [activeCall?.phase]);

  const showToast = (msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((curr) => (curr === msg ? null : curr));
    }, 2800);
  };

  const defaultActiveSim = useMemo(
    () => (simPolicy === 'ask' ? sims.find((s) => s.available) || null : sims.find((s) => s.id === simPolicy) || null),
    [simPolicy, sims]
  );

  // Unified outgoing call launcher — single central router
  const launchCallWithSim = (
    number: string,
    name: string,
    entryPoint: CallRouteLog['entryPoint'],
    resolvedSim: SimId | 'emergency',
    contact?: Contact
  ) => {
    const simSlot = resolvedSim === 'emergency' ? null : sims.find((s) => s.id === resolvedSim) || null;
    setActiveCall({
      phase: 'outgoing',
      surface: config.presentationMode,
      contact: contact || contacts.find((c) => c.number === number) || null,
      number,
      sim: simSlot,
      entryPoint,
      durationSec: 0,
      controls: { muted: false, speaker: false, hold: false, bluetooth: false, keypadOpen: false },
    });
  };

  const handlePlaceCall = (
    number: string,
    name: string,
    entryPoint: CallRouteLog['entryPoint'],
    contact?: Contact,
    incomingSim?: SimId
  ) => {
    setRouteError(null);
    const result = resolveOutgoingRoute({
      destinationNumber: number,
      destinationName: name,
      entryPoint,
      policy: simPolicy,
      sims,
      incomingSim,
    });
    setRouteLogs((prev) => [result.log, ...prev.slice(0, 49)]);

    if (result.needsSelection) {
      setPendingPrompt({ number, name, entryPoint, contact, incomingSim });
      return;
    }

    if (!result.allowed) {
      setRouteError(result.errorMessage || 'Selected SIM is unavailable.');
      return;
    }

    if (result.resolvedSim) {
      launchCallWithSim(number, name, entryPoint, result.resolvedSim, contact);
    }
  };

  const handleTriggerIncoming = (contact: Contact, incomingSim: SimId = 'sim1') => {
    const simSlot = sims.find((s) => s.id === incomingSim) || sims[0];
    setActiveCall({
      phase: 'incoming',
      surface: config.presentationMode, // STRICTLY obeys user mode — never flashes Island when Full-Screen selected
      contact,
      number: contact.number,
      sim: simSlot,
      entryPoint: 'Dialpad',
      durationSec: 0,
      controls: { muted: false, speaker: false, hold: false, bluetooth: false, keypadOpen: false },
    });
  };

  const handleEndOrDecline = (missed = false) => {
    if (!activeCall) return;
    const newRec: CallRecord = {
      id: `rec_${Date.now()}`,
      contactId: activeCall.contact?.id,
      name: activeCall.contact?.name || activeCall.number,
      number: activeCall.number,
      direction:
        activeCall.phase === 'incoming' || missed ? 'missed' : activeCall.phase === 'ongoing' ? 'outgoing' : 'outgoing',
      timestamp: 'Just now',
      durationSec: activeCall.durationSec,
      simUsed: activeCall.sim?.id || 'sim1',
      entryPoint: activeCall.entryPoint,
    };
    setRecords((prev) => [newRec, ...prev.slice(0, 49)]);
    setActiveCall(null);
  };

  const handleTestEditorScreen = (screenId: ScreenId, contact: Contact) => {
    if (screenId === 'dialpad') {
      setActiveTab('dialer');
      showToast('Viewing updated dialpad live.');
      return;
    }
    setActiveCall({
      phase: screenId,
      surface: config.presentationMode,
      contact,
      number: contact.number,
      sim: defaultActiveSim || sims[0],
      entryPoint: 'Dialpad',
      durationSec: screenId === 'ongoing' ? 42 : 0,
      controls: { muted: false, speaker: false, hold: false, bluetooth: false, keypadOpen: false },
    });
  };

  const handleApplyConfig = (next: DialerConfig, msg?: string) => {
    setConfig(next);
    if (msg) showToast(msg);
  };

  const handleSavePreset = (name: string, cfg: DialerConfig) => {
    const preset: LayoutPreset = {
      id: `preset_${Date.now()}`,
      name,
      createdAt: new Date().toLocaleDateString(),
      config: structuredClone(cfg),
    };
    setPresets((prev) => [preset, ...prev]);
    setConfig(cfg);
    showToast(`Saved preset "${name}".`);
  };

  const handleToggleFavorite = (id: string) => {
    setContacts((prev) => prev.map((c) => (c.id === id ? { ...c, favorite: !c.favorite } : c)));
  };

  const handleAddContact = (name: string, number: string, label: string) => {
    const initials = name
      .split(/\s+/)
      .map((s) => s[0])
      .join('')
      .slice(0, 2)
      .toUpperCase();
    const item: Contact = {
      id: `c_${Date.now()}`,
      name,
      number,
      label,
      company: 'Personal',
      favorite: false,
      avatarUrl: '',
      initials: initials || 'CT',
      accent: '#0284c7',
    };
    setContacts((prev) => [item, ...prev]);
    showToast(`Added ${name} to contacts.`);
  };

  const handleSelectPromptSim = (simId: SimId) => {
    if (!pendingPrompt) return;
    const slot = sims.find((s) => s.id === simId);
    if (!slot || !slot.available) {
      setRouteError(`${simId.toUpperCase()} is unavailable.`);
      setPendingPrompt(null);
      return;
    }
    const log: CallRouteLog = {
      id: `route_${Date.now()}`,
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }),
      destinationNumber: pendingPrompt.number,
      destinationName: pendingPrompt.name,
      entryPoint: pendingPrompt.entryPoint,
      configuredPolicy: 'ask',
      incomingSim: pendingPrompt.incomingSim,
      resolvedSim: simId,
      accountHandle: slot.accountHandle,
      status: 'routed',
      reason: `User selected ${slot.label} (${slot.carrier}) from Ask Every Time prompt.`,
    };
    setRouteLogs((prev) => [log, ...prev.slice(0, 49)]);
    launchCallWithSim(pendingPrompt.number, pendingPrompt.name, pendingPrompt.entryPoint, simId, pendingPrompt.contact);
    setPendingPrompt(null);
  };

  const navItems: Array<{ id: NavTab; label: string; icon: typeof Grid3X3 }> = [
    { id: 'dialer', label: 'Dialer', icon: Grid3X3 },
    { id: 'contacts', label: 'Contacts', icon: Users },
    { id: 'recents', label: 'Recents', icon: Clock },
    { id: 'customise', label: 'Customise Centre', icon: SlidersHorizontal },
    { id: 'system', label: 'SIM & System', icon: Shield },
  ];

  return (
    <div className="min-h-screen flex flex-col bg-zinc-50 dark:bg-[#090d14] text-zinc-900 dark:text-zinc-100 pb-16 md:pb-0">
      {/* Clean 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-40 h-[61px] bg-white/88 dark:bg-[#090d14]/88 backdrop-blur-md border-b border-zinc-200 dark:border-zinc-800/80 px-4 sm:px-6 flex items-center justify-between gap-8">
        {/* Zone 1: Brand Wordmark */}
        <button
          type="button"
          onClick={() => setActiveTab('dialer')}
          className="text-lg font-semibold tracking-tight text-zinc-900 dark:text-zinc-50 whitespace-nowrap shrink-0"
          style={{ fontFamily: '"Plus Jakarta Sans", sans-serif' }}
        >
          Dialer 2.0
        </button>

        {/* Zone 2: Primary Navigation Links */}
        <nav className="hidden md:flex items-center gap-6 text-sm font-medium" aria-label="Primary navigation">
          {navItems.map((item) => {
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveTab(item.id)}
                className={`py-1 transition-colors whitespace-nowrap shrink-0 border-b-2 ${
                  active
                    ? 'text-zinc-900 dark:text-white border-sky-500'
                    : 'text-zinc-500 dark:text-zinc-400 border-transparent hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
              >
                {item.label}
              </button>
            );
          })}
        </nav>

        {/* Zone 3: Single Primary Action */}
        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={() => handleTriggerIncoming(contacts[0], 'sim1')}
            className="h-9 px-4 rounded-lg bg-sky-600 hover:bg-sky-500 text-white text-xs font-semibold transition-colors whitespace-nowrap shrink-0"
          >
            Test Incoming
          </button>
        </div>
      </header>

      {/* Explicit SIM Routing Error Banner (Zero silent SIM 1 fallback!) */}
      {routeError && (
        <div className="bg-red-500/12 border-b border-red-500/30 px-4 py-2.5 flex items-center justify-between gap-3 text-sm text-red-700 dark:text-red-300">
          <div className="flex items-center gap-2">
            <AlertCircle size={16} className="shrink-0" />
            <span>{routeError}</span>
          </div>
          <button
            type="button"
            onClick={() => setRouteError(null)}
            aria-label="Dismiss error"
            className="p-1 hover:bg-red-500/20 rounded"
          >
            <X size={15} />
          </button>
        </div>
      )}

      {/* Main Content Area */}
      <div className="flex-1 min-h-0">
        {activeTab === 'dialer' && (
          <DialerView
            config={config}
            contacts={contacts}
            records={records}
            activeSim={defaultActiveSim}
            simPolicy={simPolicy}
            onPlaceCall={handlePlaceCall}
            onTriggerIncoming={handleTriggerIncoming}
            onOpenCustomise={() => setActiveTab('customise')}
            onOpenSimSystem={() => setActiveTab('system')}
          />
        )}

        {activeTab === 'contacts' && (
          <ContactsView
            contacts={contacts}
            onCall={(number, name, entryPoint, contact) => handlePlaceCall(number, name, entryPoint, contact)}
            onToggleFavorite={handleToggleFavorite}
            onAddContact={handleAddContact}
          />
        )}

        {activeTab === 'recents' && (
          <RecentsView
            records={records}
            contacts={contacts}
            onCallback={(number, name, entryPoint, contact, incomingSim) =>
              handlePlaceCall(number, name, entryPoint, contact, incomingSim)
            }
          />
        )}

        {activeTab === 'customise' && (
          <CustomiseCentre
            config={config}
            contacts={contacts}
            presets={presets}
            onApplyConfig={handleApplyConfig}
            onSavePreset={handleSavePreset}
            onDeletePreset={(id) => setPresets((prev) => prev.filter((p) => p.id !== id))}
            onTestScreen={handleTestEditorScreen}
          />
        )}

        {activeTab === 'system' && (
          <SimSystemView
            config={config}
            sims={sims}
            simPolicy={simPolicy}
            routeLogs={routeLogs}
            checklist={checklist}
            sampleContact={contacts[0]}
            onSetSimPolicy={(p) => {
              setSimPolicy(p);
              showToast(`Central default SIM policy set to ${p === 'ask' ? 'Ask Every Time' : p.toUpperCase()}.`);
            }}
            onToggleSimAvailable={(simId) => {
              setSims((prev) => prev.map((s) => (s.id === simId ? { ...s, available: !s.available } : s)));
            }}
            onSetPresentationMode={(mode) => {
              setConfig((prev) => ({ ...prev, presentationMode: mode }));
              showToast(`Call presentation set to ${mode === 'fullscreen' ? 'Full-Screen' : 'Dynamic Island'}.`);
            }}
            onSetLowPerf={(enabled) => {
              setConfig((prev) => ({ ...prev, lowPerformanceMode: enabled }));
              showToast(enabled ? 'Low-performance mode enabled.' : 'Standard Liquid Glass rendering enabled.');
            }}
            onSetThemeMode={(mode) => setConfig((prev) => ({ ...prev, themeMode: mode }))}
            onToggleChecklist={(id) =>
              setChecklist((prev) => prev.map((item) => (item.id === id ? { ...item, checked: !item.checked } : item)))
            }
            onRunNotificationCallbackTest={() =>
              handlePlaceCall(contacts[0].number, contacts[0].name, 'Notification Action', contacts[0], 'sim1')
            }
            onRunEmergencyTest={() => handlePlaceCall('112', 'Emergency Services', 'Emergency')}
          />
        )}
      </div>

      {/* Mobile Bottom Navigation Bar */}
      <nav
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 h-16 bg-white/92 dark:bg-[#090d14]/92 backdrop-blur-md border-t border-zinc-200 dark:border-zinc-800 grid grid-cols-5"
        aria-label="Mobile navigation"
      >
        {navItems.map((item) => {
          const Icon = item.icon;
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setActiveTab(item.id)}
              className={`flex flex-col items-center justify-center gap-1 min-h-[44px] ${
                active ? 'text-sky-600 dark:text-sky-400' : 'text-zinc-500 dark:text-zinc-400'
              }`}
            >
              <Icon size={18} />
              <span className="text-[10px] font-medium truncate max-w-[68px]">
                {item.id === 'customise' ? 'Customise' : item.id === 'system' ? 'SIM' : item.label}
              </span>
            </button>
          );
        })}
      </nav>

      {/* Ask Every Time SIM Picker Dialog */}
      {pendingPrompt && (
        <div className="fixed inset-0 z-[130] bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-sm rounded-2xl bg-white dark:bg-[#111722] border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xl space-y-4">
            <div>
              <h3 className="text-base font-semibold text-zinc-900 dark:text-zinc-50">Choose SIM to call</h3>
              <p className="mt-1 text-xs text-zinc-500 dark:text-zinc-400">
                {pendingPrompt.name} · {pendingPrompt.entryPoint}
              </p>
            </div>
            <div className="space-y-2">
              {sims.map((slot) => (
                <button
                  key={slot.id}
                  type="button"
                  disabled={!slot.available}
                  onClick={() => handleSelectPromptSim(slot.id)}
                  className="w-full p-3 rounded-xl border border-zinc-200 dark:border-zinc-700 hover:border-sky-500 disabled:opacity-40 text-left flex items-center justify-between transition-colors"
                >
                  <div>
                    <div className="text-sm font-medium">
                      {slot.label} · {slot.carrier}
                    </div>
                    <div className="text-xs text-zinc-500 font-mono tabular-nums">{slot.number}</div>
                  </div>
                  <span className="text-xs text-zinc-500">{slot.available ? slot.network : 'Unavailable'}</span>
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={() => setPendingPrompt(null)}
              className="w-full h-9 rounded-lg border border-zinc-300 dark:border-zinc-700 text-xs font-medium"
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      {/* Active Call: Strictly renders Full-Screen OR Dynamic Island per user mode */}
      {activeCall && activeCall.surface === 'fullscreen' && (
        <LiveCallOverlay
          config={config}
          phase={activeCall.phase}
          contact={activeCall.contact}
          number={activeCall.number}
          activeSim={activeCall.sim}
          durationSec={activeCall.durationSec}
          callControls={activeCall.controls}
          onAccept={() => setActiveCall((prev) => (prev ? { ...prev, phase: 'ongoing', durationSec: 0 } : null))}
          onDecline={() => handleEndOrDecline(true)}
          onEnd={() => handleEndOrDecline(false)}
          onToggleControl={(key) =>
            setActiveCall((prev) =>
              prev ? { ...prev, controls: { ...prev.controls, [key]: !prev.controls[key] } } : null
            )
          }
          onMinimizeToIsland={() =>
            setActiveCall((prev) => (prev ? { ...prev, surface: 'dynamic_island' } : null))
          }
        />
      )}

      {activeCall && activeCall.surface === 'dynamic_island' && (
        <DynamicIslandCall
          phase={activeCall.phase}
          contact={activeCall.contact}
          number={activeCall.number}
          activeSim={activeCall.sim}
          durationSec={activeCall.durationSec}
          muted={activeCall.controls.muted}
          speaker={activeCall.controls.speaker}
          lowPerformanceMode={config.lowPerformanceMode}
          onAccept={() => setActiveCall((prev) => (prev ? { ...prev, phase: 'ongoing', durationSec: 0 } : null))}
          onDecline={() => handleEndOrDecline(true)}
          onEnd={() => handleEndOrDecline(false)}
          onToggleMute={() =>
            setActiveCall((prev) =>
              prev ? { ...prev, controls: { ...prev.controls, muted: !prev.controls.muted } } : null
            )
          }
          onToggleSpeaker={() =>
            setActiveCall((prev) =>
              prev ? { ...prev, controls: { ...prev.controls, speaker: !prev.controls.speaker } } : null
            )
          }
          onExpandFullScreen={() =>
            setActiveCall((prev) => (prev ? { ...prev, surface: 'fullscreen' } : null))
          }
        />
      )}

      {/* Subtle Toast */}
      {toast && (
        <div
          role="status"
          className="fixed bottom-20 md:bottom-6 left-1/2 -translate-x-1/2 z-[140] px-4 py-2.5 rounded-xl bg-zinc-900 dark:bg-zinc-100 text-white dark:text-zinc-900 text-xs font-medium shadow-xl whitespace-nowrap"
        >
          {toast}
        </div>
      )}
    </div>
  );
}
