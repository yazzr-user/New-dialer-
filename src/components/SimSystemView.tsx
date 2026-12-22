import { AlertTriangle, CheckSquare, Download, ShieldAlert, Smartphone, Square } from 'lucide-react';
import { CallRouteLog, Contact, DialerConfig, SimPolicy, SimSlot } from '../types/dialer';
import { downloadJsonFile, generateAndroidBlueprint } from '../engine/androidExport';

interface SimSystemViewProps {
  config: DialerConfig;
  sims: SimSlot[];
  simPolicy: SimPolicy;
  routeLogs: CallRouteLog[];
  checklist: Array<{ id: string; group: string; label: string; checked: boolean }>;
  sampleContact: Contact;
  onSetSimPolicy: (policy: SimPolicy) => void;
  onToggleSimAvailable: (simId: 'sim1' | 'sim2') => void;
  onSetPresentationMode: (mode: 'fullscreen' | 'dynamic_island') => void;
  onSetLowPerf: (enabled: boolean) => void;
  onSetThemeMode: (mode: 'dark' | 'light') => void;
  onToggleChecklist: (id: string) => void;
  onRunNotificationCallbackTest: () => void;
  onRunEmergencyTest: () => void;
}

export function SimSystemView({
  config,
  sims,
  simPolicy,
  routeLogs,
  checklist,
  sampleContact,
  onSetSimPolicy,
  onToggleSimAvailable,
  onSetPresentationMode,
  onSetLowPerf,
  onSetThemeMode,
  onToggleChecklist,
  onRunNotificationCallbackTest,
  onRunEmergencyTest,
}: SimSystemViewProps) {
  const handleExportBlueprint = () => {
    const bp = generateAndroidBlueprint(config, simPolicy);
    downloadJsonFile(bp.filename, JSON.parse(bp.content));
  };

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-8">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-6 border-b border-zinc-200 dark:border-zinc-800/80">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50">
            SIM Routing & System
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            Central outgoing SIM manager, call presentation mode, Realme 8 5G performance profile, and bug-prevention audit.
          </p>
        </div>
        <button
          type="button"
          onClick={handleExportBlueprint}
          className="h-10 px-4 rounded-lg bg-zinc-900 dark:bg-zinc-100 text-white dark:text-zinc-900 text-sm font-medium flex items-center gap-2 whitespace-nowrap shrink-0 self-start sm:self-auto"
        >
          <Download size={15} />
          Export Android Blueprint
        </button>
      </div>

      {/* Central Default SIM Policy */}
      <section className="space-y-4">
        <div>
          <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-50">
            01. Central Default SIM Manager
          </h2>
          <p className="text-sm text-zinc-600 dark:text-zinc-400">
            Every entry point uses this single policy. If the configured SIM is unavailable, calls are explicitly blocked instead of silently falling back to SIM 1.
          </p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          {([
            { id: 'sim1', title: 'Always SIM 1', sub: sims[0].carrier },
            { id: 'sim2', title: 'Always SIM 2', sub: sims[1].carrier },
            { id: 'ask', title: 'Ask Every Time', sub: 'Safe prompt before dialing' },
          ] as const).map((opt) => (
            <button
              key={opt.id}
              type="button"
              onClick={() => onSetSimPolicy(opt.id)}
              className={`p-4 rounded-xl text-left border transition-colors ${
                simPolicy === opt.id
                  ? 'bg-sky-500/10 border-sky-500 text-zinc-900 dark:text-zinc-50'
                  : 'bg-white dark:bg-[#101621] border-zinc-200 dark:border-zinc-800 text-zinc-700 dark:text-zinc-300 hover:border-zinc-400 dark:hover:border-zinc-600'
              }`}
            >
              <div className="text-sm font-semibold">{opt.title}</div>
              <div className="mt-0.5 text-xs text-zinc-500 dark:text-zinc-400">{opt.sub}</div>
            </button>
          ))}
        </div>

        {/* Simulated Hardware SIM Slots */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-1">
          {sims.map((sim) => (
            <div
              key={sim.id}
              className="p-4 rounded-xl bg-white dark:bg-[#101621] border border-zinc-200 dark:border-zinc-800 flex items-center justify-between gap-4"
            >
              <div className="min-w-0">
                <div className="flex items-center gap-2 text-sm font-medium">
                  <span>{sim.label} — {sim.carrier}</span>
                </div>
                <div className="mt-0.5 text-xs text-zinc-500 dark:text-zinc-400 font-mono tabular-nums truncate">
                  {sim.accountHandle} · {sim.network}
                </div>
              </div>
              <button
                type="button"
                onClick={() => onToggleSimAvailable(sim.id)}
                className={`h-8 px-3 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 transition-colors ${
                  sim.available
                    ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 hover:bg-emerald-500/25'
                    : 'bg-red-500/15 text-red-700 dark:text-red-300 hover:bg-red-500/25'
                }`}
              >
                {sim.available ? 'Available' : 'Unavailable'}
              </button>
            </div>
          ))}
        </div>

        {/* Live Routing Tests */}
        <div className="flex flex-wrap items-center gap-2 pt-1">
          <button
            type="button"
            onClick={onRunNotificationCallbackTest}
            className="h-9 px-3.5 rounded-lg border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-xs font-medium"
          >
            Test Missed-Call Notification Callback ({sampleContact.name} · incoming SIM 1)
          </button>
          <button
            type="button"
            onClick={onRunEmergencyTest}
            className="h-9 px-3.5 rounded-lg border border-amber-500/40 text-amber-700 dark:text-amber-300 hover:bg-amber-500/10 text-xs font-medium flex items-center gap-1.5"
          >
            <ShieldAlert size={14} />
            Test Emergency Bypass (112)
          </button>
        </div>

        {/* Routing Audit Log */}
        <div className="rounded-xl bg-white dark:bg-[#101621] border border-zinc-200 dark:border-zinc-800 overflow-hidden">
          <div className="px-4 py-2.5 border-b border-zinc-200 dark:border-zinc-800 text-xs font-semibold text-zinc-700 dark:text-zinc-300">
            Routing Audit Log ({routeLogs.length})
          </div>
          <div className="divide-y divide-zinc-100 dark:divide-zinc-800/80 max-h-60 overflow-y-auto">
            {routeLogs.length === 0 ? (
              <div className="p-6 text-center text-xs text-zinc-500">
                Place any call from Dialpad, Contacts, Recents, or Notification test to inspect PhoneAccountHandle routing.
              </div>
            ) : (
              routeLogs.map((log) => (
                <div key={log.id} className="px-4 py-2.5 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-1">
                  <div className="min-w-0">
                    <div className="flex items-center gap-2 font-medium text-zinc-900 dark:text-zinc-100">
                      <span>{log.destinationName}</span>
                      <span className="text-zinc-400">·</span>
                      <span className="text-zinc-500 dark:text-zinc-400 font-normal">{log.entryPoint}</span>
                    </div>
                    <div className="text-zinc-500 dark:text-zinc-400 mt-0.5 flex items-center gap-1.5">
                      {log.status === 'blocked_unavailable' && <AlertTriangle size={12} className="text-red-500 shrink-0" />}
                      <span>{log.reason}</span>
                    </div>
                  </div>
                  <div className="font-mono tabular-nums text-[11px] text-zinc-500 shrink-0">
                    {log.timestamp}
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      </section>

      {/* Call Presentation & Hardware Performance */}
      <section className="grid grid-cols-1 md:grid-cols-2 gap-6 pt-2 border-t border-zinc-200 dark:border-zinc-800/80">
        <div className="space-y-3 pt-4">
          <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-50">
            02. Call Presentation Mode
          </h2>
          <p className="text-sm text-zinc-600 dark:text-zinc-400">
            Full-screen and Dynamic Island are strictly independent. When Full-Screen is selected, Dynamic Island is never shown first.
          </p>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => onSetPresentationMode('fullscreen')}
              className={`flex-1 h-11 rounded-lg border text-xs font-medium transition-colors ${
                config.presentationMode === 'fullscreen'
                  ? 'bg-sky-500/15 border-sky-500 text-sky-700 dark:text-sky-300'
                  : 'bg-white dark:bg-[#101621] border-zinc-200 dark:border-zinc-800'
              }`}
            >
              Full-Screen Call
            </button>
            <button
              type="button"
              onClick={() => onSetPresentationMode('dynamic_island')}
              className={`flex-1 h-11 rounded-lg border text-xs font-medium transition-colors ${
                config.presentationMode === 'dynamic_island'
                  ? 'bg-sky-500/15 border-sky-500 text-sky-700 dark:text-sky-300'
                  : 'bg-white dark:bg-[#101621] border-zinc-200 dark:border-zinc-800'
              }`}
            >
              Dynamic Island
            </button>
          </div>
        </div>

        <div className="space-y-3 pt-4">
          <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-50">
            03. Device & Theme Profile
          </h2>
          <div className="p-4 rounded-xl bg-white dark:bg-[#101621] border border-zinc-200 dark:border-zinc-800 space-y-3">
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <Smartphone size={16} className="text-zinc-400" />
                <div>
                  <div className="text-xs font-medium">Low-Performance Mode (RMX3241)</div>
                  <div className="text-[11px] text-zinc-500">Disables SVG refraction & blur loops for 4 GB RAM</div>
                </div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={config.lowPerformanceMode}
                onClick={() => onSetLowPerf(!config.lowPerformanceMode)}
                className={`w-11 h-6 rounded-full p-0.5 transition-colors ${
                  config.lowPerformanceMode ? 'bg-sky-600' : 'bg-zinc-300 dark:bg-zinc-700'
                }`}
              >
                <span
                  className={`block w-5 h-5 rounded-full bg-white shadow transition-transform ${
                    config.lowPerformanceMode ? 'translate-x-5' : ''
                  }`}
                />
              </button>
            </div>

            <div className="flex items-center justify-between gap-3 pt-3 border-t border-zinc-100 dark:border-zinc-800">
              <div>
                <div className="text-xs font-medium">Workspace Appearance</div>
                <div className="text-[11px] text-zinc-500">System ringtone & vibration remain untouched</div>
              </div>
              <div className="flex items-center gap-1 p-0.5 rounded-lg bg-zinc-100 dark:bg-zinc-900">
                {(['dark', 'light'] as const).map((m) => (
                  <button
                    key={m}
                    type="button"
                    onClick={() => onSetThemeMode(m)}
                    className={`px-2.5 py-1 rounded text-xs font-medium capitalize ${
                      config.themeMode === m
                        ? 'bg-white dark:bg-zinc-800 text-zinc-900 dark:text-zinc-100 shadow-sm'
                        : 'text-zinc-500'
                    }`}
                  >
                    {m}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Bug Prevention Audit & Imported Reference Inventory */}
      <section className="space-y-3 pt-4 border-t border-zinc-200 dark:border-zinc-800/80">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-50">
              04. Bug-Prevention Audit
            </h2>
            <p className="text-sm text-zinc-600 dark:text-zinc-400">
              Verified architectural safeguards from previous SONIC AI DIALER issues and imported Liquid Glass UI pack.
            </p>
          </div>
          <span className="text-xs font-mono tabular-nums text-zinc-500">
            {checklist.filter((c) => c.checked).length}/{checklist.length} checked
          </span>
        </div>

        <div className="divide-y divide-zinc-200 dark:divide-zinc-800 border-t border-b border-zinc-200 dark:border-zinc-800">
          {checklist.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => onToggleChecklist(item.id)}
              className="w-full py-2.5 px-2 flex items-center gap-3 text-left hover:bg-zinc-100/70 dark:hover:bg-white/[0.02] transition-colors"
            >
              {item.checked ? (
                <CheckSquare size={16} className="text-emerald-500 shrink-0" />
              ) : (
                <Square size={16} className="text-zinc-400 shrink-0" />
              )}
              <span className="text-sm text-zinc-800 dark:text-zinc-200 flex-1">{item.label}</span>
              <span className="text-xs text-zinc-500 hidden sm:inline">{item.group}</span>
            </button>
          ))}
        </div>

        <div className="pt-2 text-xs text-zinc-500 dark:text-zinc-400 space-y-1">
          <div>
            Imported UI source: <span className="font-mono text-zinc-700 dark:text-zinc-300">github.com/yazzr-user/UI-command-</span> (Liquid_Glass_AI_Studio_Pack.zip — UNIFIED_DESIGN.md, LiquidGlassShowcase.tsx, CSS fallbacks)
          </div>
          <div>
            Target Android repository: <span className="font-mono text-zinc-700 dark:text-zinc-300">github.com/yasar-7/DIALER-2.0</span> (export blueprint above for Kotlin/Compose + GitHub Actions APK workflow)
          </div>
        </div>
      </section>
    </div>
  );
}
