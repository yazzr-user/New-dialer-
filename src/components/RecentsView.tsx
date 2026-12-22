import { useState } from 'react';
import { PhoneCall, PhoneIncoming, PhoneMissed, PhoneOutgoing } from 'lucide-react';
import { CallRecord, CallRouteLog, Contact } from '../types/dialer';
import { formatCallDuration } from '../engine/dtmf';
import { GlassButton, GlassSegmentedControl, LiquidGlassSurface } from './GlassUI';

interface RecentsViewProps {
  records: CallRecord[];
  contacts: Contact[];
  themeMode: 'dark' | 'light';
  lowPerformanceMode: boolean;
  onCallback: (
    number: string,
    name: string,
    entryPoint: CallRouteLog['entryPoint'],
    contact?: Contact,
    incomingSim?: 'sim1' | 'sim2'
  ) => void;
}

export function RecentsView({
  records,
  contacts,
  themeMode,
  lowPerformanceMode,
  onCallback,
}: RecentsViewProps) {
  const [filter, setFilter] = useState<'all' | 'missed' | 'incoming' | 'outgoing'>('all');

  const visible = records.filter((r) => (filter === 'all' ? true : r.direction === filter));

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-950 dark:text-white">
            Recent Calls
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-300/75">
            Callbacks ignore the original incoming SIM and follow your central default SIM policy.
          </p>
        </div>

        <GlassSegmentedControl
          value={filter}
          onChange={setFilter}
          options={[
            { value: 'all', label: 'All' },
            { value: 'missed', label: 'Missed' },
            { value: 'incoming', label: 'Incoming' },
            { value: 'outgoing', label: 'Outgoing' },
          ]}
          className="self-start sm:self-auto"
        />
      </div>

      <LiquidGlassSurface
        variant="frosted"
        cornerRadius={24}
        lowPerformanceMode={lowPerformanceMode}
        themeMode={themeMode}
        className="overflow-hidden"
      >
        <div className="divide-y divide-black/[0.06] dark:divide-white/[0.08]">
          {visible.length === 0 ? (
            <div className="py-12 text-center text-sm text-zinc-500 dark:text-zinc-300/70">
              No {filter} calls recorded.
            </div>
          ) : (
            visible.map((rec) => {
              const matched = contacts.find((c) => c.id === rec.contactId || c.number === rec.number);
              const isMissed = rec.direction === 'missed';
              return (
                <div
                  key={rec.id}
                  className="px-4 py-3.5 flex items-center gap-3.5 hover:bg-black/[0.03] dark:hover:bg-white/[0.04] transition-colors"
                >
                  <div
                    className={`lg-rim-edge w-10 h-10 rounded-full flex items-center justify-center shrink-0 ${
                      isMissed
                        ? 'lg-mat-danger text-white'
                        : rec.direction === 'incoming'
                        ? 'lg-mat-tinted text-white'
                        : 'lg-mat-success text-white'
                    }`}
                  >
                    {isMissed ? (
                      <PhoneMissed size={16} />
                    ) : rec.direction === 'incoming' ? (
                      <PhoneIncoming size={16} />
                    ) : (
                      <PhoneOutgoing size={16} />
                    )}
                  </div>

                  <div className="min-w-0 flex-1">
                    <div
                      className={`text-sm font-semibold truncate ${
                        isMissed
                          ? 'text-red-600 dark:text-red-300'
                          : 'text-zinc-950 dark:text-white'
                      }`}
                    >
                      {rec.name}
                    </div>
                    <div className="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-zinc-600 dark:text-zinc-300/70 tabular-nums">
                      <span className="font-mono">{rec.number}</span>
                      <span aria-hidden="true">·</span>
                      <span>{rec.timestamp}</span>
                      <span aria-hidden="true">·</span>
                      <span>Received on {rec.simUsed.toUpperCase()}</span>
                      {rec.durationSec > 0 && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span className="font-mono">{formatCallDuration(rec.durationSec)}</span>
                        </>
                      )}
                    </div>
                  </div>

                  <GlassButton
                    variant="clear"
                    size="sm"
                    onClick={() =>
                      onCallback(
                        rec.number,
                        rec.name,
                        isMissed ? 'Missed Callback' : 'Recent Calls',
                        matched,
                        rec.direction === 'incoming' || rec.direction === 'missed' ? rec.simUsed : undefined
                      )
                    }
                    className="rounded-full h-9 px-3.5"
                  >
                    <PhoneCall size={14} />
                    Call back
                  </GlassButton>
                </div>
              );
            })
          )}
        </div>
      </LiquidGlassSurface>
    </div>
  );
}
