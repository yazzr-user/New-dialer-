import { AlertTriangle, CheckSquare, Download, ShieldAlert, Smartphone, Square } from 'lucide-react';
import { CallRouteLog, Contact, DialerConfig, SimPolicy, SimSlot } from '../types/dialer';
import { downloadJsonFile, generateAndroidBlueprint } from '../engine/androidExport';
import { GlassButton, GlassSegmentedControl, GlassSwitch, LiquidGlassSurface } from './GlassUI';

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
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-950 dark:text-white">
            SIM Routing & System
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-300/75">
            Central outgoing SIM policy, call presentation mode, Realme 8 5G profile, and release audit.
          </p>
        </div>
        <GlassButton
          variant="clear"
          size="md"
          onClick={handleExportBlueprint}
          className="h-10 px-4 rounded-xl self-start sm:self-auto"
        >
          <Download size={15} />
          Export Android Blueprint
        </GlassButton>
      </div>

      {/* 01. Central Default SIM Manager */}
      <LiquidGlassSurface
        variant="frosted"
        cornerRadius={24}
        lowPerformanceMode={config.lowPerformanceMode}
        themeMode={config.themeMode}
        className="p-5 space-y-4"
      >
        <div>
          <h2 className="text-base font-semibold text-zinc-950 dark:text-white">
            01. Central Default SIM Manager
          </h2>
          <p className="mt-0.5 text-xs text-zinc-600 dark:text-zinc-300/75">
            Every outgoing call entry point uses this single policy. Unavailable SIMs raise an explicit error — zero silent SIM 1 fallback.
          </p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          {([
            { id: 'sim1', title: 'Always SIM 1', sub: sims[0].carrier },
            { id: 'sim2', title: 'Always SIM 2', sub: sims[1].carrier },
            { id: 'ask', title: 'Ask Every Time', sub: 'Safe prompt before dialing' },
          ] as const).map((opt) => {
            const active = simPolicy === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => onSetSimPolicy(opt.id)}
                className={`lg-rim-edge lg-spring-press p-4 rounded-2xl text-left transition-colors ${
                  active
                    ? 'lg-mat-tinted text-white'
                    : 'lg-mat-clear text-zinc-900 dark:text-zinc-100'
                }`}
              >
                <div className="text-sm font-semibold">{opt.title}</div>
                <div className={`mt-0.5 text-xs ${active ? 'text-sky-100' : 'text-zinc-500 dark:text-zinc-400'}`}>
                  {opt.sub}
                </div>
              </button>
            );
          })}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {sims.map((sim) => (
            <div
              key={sim.id}
              className="lg-mat-recessed p-4 rounded-2xl flex items-center justify-between gap-4"
            >
              <div className="min-w-0">
                <div className="text-sm font-semibold text-zinc-950 dark:text-white">
                  {sim.label} — {sim.carrier}
                </div>
                <div className="mt-0.5 text-xs text-zinc-600 dark:text-zinc-400 font-mono tabular-nums truncate">
                  {sim.accountHandle} · {sim.network}
                </div>
              </div>
              <GlassButton
                variant={sim.available ? 'success' : 'danger'}
                size="sm"
                onClick={() => onToggleSimAvailable(sim.id)}
                className="rounded-full h-8 px-3.5"
              >
                {sim.available ? 'Available' : 'Unavailable'}
              </GlassButton>
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-2 pt-1">
          <GlassButton
            variant="clear"
            size="sm"
            onClick={onRunNotificationCallbackTest}
            className="h-9 rounded-xl"
          >
            Test Notification Callback ({sampleContact.name} · incoming SIM 1)
          </GlassButton>
          <GlassButton
            variant="clear"
            size="sm"
            onClick={onRunEmergencyTest}
            className="h-9 rounded-xl text-amber-600 dark:text-amber-300"
          >
            <ShieldAlert size={14} />
            Test Emergency Bypass (112)
          </GlassButton>
        </div>

        <div className="lg-mat-recessed rounded-2xl overflow-hidden">
          <div className="px-4 py-2.5 border-b border-black/[0.06] dark:border-white/[0.08] text-xs font-semibold text-zinc-700 dark:text-zinc-200">
            Routing Audit Log ({routeLogs.length})
          </div>
          <div className="divide-y divide-black/[0.05] dark:divide-white/[0.07] max-h-56 overflow-y-auto">
            {routeLogs.length === 0 ? (
              <div className="p-6 text-center text-xs text-zinc-500">
                Place any call from Dialpad, Contacts, Recents, or Notification test to verify PhoneAccountHandle routing.
              </div>
            ) : (
              routeLogs.map((log) => (
                <div
                  key={log.id}
                  className="px-4 py-2.5 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-1"
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2 font-medium text-zinc-950 dark:text-white">
                      <span>{log.destinationName}</span>
                      <span className="text-zinc-400">·</span>
                      <span className="text-zinc-500 dark:text-zinc-400 font-normal">{log.entryPoint}</span>
                    </div>
                    <div className="text-zinc-600 dark:text-zinc-400 mt-0.5 flex items-center gap-1.5">
                      {log.status === 'blocked_unavailable' && (
                        <AlertTriangle size={12} className="text-red-400 shrink-0" />
                      )}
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
      </LiquidGlassSurface>

      {/* 02. Call Presentation & Hardware Profile */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        <LiquidGlassSurface
          variant="frosted"
          cornerRadius={24}
          lowPerformanceMode={config.lowPerformanceMode}
          themeMode={config.themeMode}
          className="p-5 space-y-4"
        >
          <div>
            <h2 className="text-base font-semibold text-zinc-950 dark:text-white">
              02. Call Presentation Mode
            </h2>
            <p className="mt-0.5 text-xs text-zinc-600 dark:text-zinc-300/75">
              When Full-Screen is active, Dynamic Island is never shown first.
            </p>
          </div>
          <GlassSegmentedControl
            size="md"
            value={config.presentationMode}
            onChange={onSetPresentationMode}
            options={[
              { value: 'fullscreen', label: 'Full-Screen Call' },
              { value: 'dynamic_island', label: 'Dynamic Island' },
            ]}
            className="w-full"
          />
        </LiquidGlassSurface>

        <LiquidGlassSurface
          variant="frosted"
          cornerRadius={24}
          lowPerformanceMode={config.lowPerformanceMode}
          themeMode={config.themeMode}
          className="p-5 space-y-4"
        >
          <h2 className="text-base font-semibold text-zinc-950 dark:text-white">
            03. Device & Theme Profile
          </h2>

          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-2.5">
              <Smartphone size={16} className="text-zinc-500 dark:text-zinc-400 shrink-0" />
              <div>
                <div className="text-xs font-semibold text-zinc-950 dark:text-white">
                  Low-Performance Mode (RMX3241)
                </div>
                <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                  Disables refraction & blur for 4 GB RAM
                </div>
              </div>
            </div>
            <GlassSwitch
              checked={config.lowPerformanceMode}
              onChange={onSetLowPerf}
              ariaLabel="Toggle low-performance mode"
            />
          </div>

          <div className="flex items-center justify-between gap-3 pt-3 border-t border-black/[0.06] dark:border-white/[0.08]">
            <div>
              <div className="text-xs font-semibold text-zinc-950 dark:text-white">Workspace Theme</div>
              <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                Ringtone & vibration stay system-managed
              </div>
            </div>
            <GlassSegmentedControl
              value={config.themeMode}
              onChange={onSetThemeMode}
              options={[
                { value: 'dark', label: 'Dark' },
                { value: 'light', label: 'Light' },
              ]}
            />
          </div>
        </LiquidGlassSurface>
      </div>

      {/* 04. Bug-Prevention Audit */}
      <LiquidGlassSurface
        variant="frosted"
        cornerRadius={24}
        lowPerformanceMode={config.lowPerformanceMode}
        themeMode={config.themeMode}
        className="p-5 space-y-4"
      >
        <div className="flex items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-semibold text-zinc-950 dark:text-white">
              04. Bug-Prevention Audit
            </h2>
            <p className="mt-0.5 text-xs text-zinc-600 dark:text-zinc-300/75">
              Verified safeguards against prior SONIC AI DIALER regressions.
            </p>
          </div>
          <span className="text-xs font-mono tabular-nums text-zinc-500 dark:text-zinc-300">
            {checklist.filter((c) => c.checked).length}/{checklist.length} verified
          </span>
        </div>

        <div className="divide-y divide-black/[0.05] dark:divide-white/[0.07]">
          {checklist.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => onToggleChecklist(item.id)}
              className="w-full py-2.5 px-1.5 flex items-center gap-3 text-left hover:bg-black/[0.025] dark:hover:bg-white/[0.03] rounded-lg transition-colors"
            >
              {item.checked ? (
                <CheckSquare size={16} className="text-emerald-500 shrink-0" />
              ) : (
                <Square size={16} className="text-zinc-400 shrink-0" />
              )}
              <span className="text-sm text-zinc-800 dark:text-zinc-100 flex-1">{item.label}</span>
              <span className="text-xs text-zinc-500 hidden sm:inline">{item.group}</span>
            </button>
          ))}
        </div>

        <div className="pt-2 text-xs text-zinc-500 dark:text-zinc-400 space-y-1 border-t border-black/[0.06] dark:border-white/[0.08]">
          <div>
            UI Reference: <span className="font-mono text-zinc-700 dark:text-zinc-200">github.com/yazzr-user/UI-command-</span> (Liquid Glass AI Studio Pack)
          </div>
          <div>
            Target Android Repo: <span className="font-mono text-zinc-700 dark:text-zinc-200">github.com/yasar-7/DIALER-2.0</span>
          </div>
        </div>
      </LiquidGlassSurface>
    </div>
  );
}
