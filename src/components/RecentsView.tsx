import { useState } from 'react';
import { PhoneIncoming, PhoneMissed, PhoneOutgoing, PhoneCall } from 'lucide-react';
import { CallRecord, CallRouteLog, Contact } from '../types/dialer';
import { formatCallDuration } from '../engine/dtmf';

interface RecentsViewProps {
  records: CallRecord[];
  contacts: Contact[];
  onCallback: (
    number: string,
    name: string,
    entryPoint: CallRouteLog['entryPoint'],
    contact?: Contact,
    incomingSim?: 'sim1' | 'sim2'
  ) => void;
}

export function RecentsView({ records, contacts, onCallback }: RecentsViewProps) {
  const [filter, setFilter] = useState<'all' | 'missed' | 'incoming' | 'outgoing'>('all');

  const visible = records.filter((r) => (filter === 'all' ? true : r.direction === filter));

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-6 border-b border-zinc-200 dark:border-zinc-800/80">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50">
            Recent Calls
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            Callbacks ignore the original incoming SIM and always obey your central default SIM policy.
          </p>
        </div>

        <div className="flex items-center gap-1 p-1 rounded-lg bg-zinc-200/70 dark:bg-zinc-900 self-start sm:self-auto">
          {(['all', 'missed', 'incoming', 'outgoing'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setFilter(tab)}
              className={`px-3 py-1.5 rounded-md text-xs font-medium capitalize transition-colors whitespace-nowrap shrink-0 ${
                filter === tab
                  ? 'bg-white dark:bg-zinc-800 text-zinc-900 dark:text-zinc-50 shadow-sm'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              {tab}
            </button>
          ))}
        </div>
      </div>

      <div className="mt-4 divide-y divide-zinc-200 dark:divide-zinc-800/80 border-b border-zinc-200 dark:border-zinc-800/80">
        {visible.length === 0 ? (
          <div className="py-12 text-center text-sm text-zinc-500 dark:text-zinc-400">
            No {filter} calls recorded.
          </div>
        ) : (
          visible.map((rec) => {
            const matched = contacts.find((c) => c.id === rec.contactId || c.number === rec.number);
            const isMissed = rec.direction === 'missed';
            return (
              <div
                key={rec.id}
                className="py-3.5 px-2 flex items-center gap-4 hover:bg-zinc-100/70 dark:hover:bg-white/[0.025] transition-colors"
              >
                <div
                  className={`w-10 h-10 rounded-full flex items-center justify-center shrink-0 ${
                    isMissed
                      ? 'bg-red-500/12 text-red-600 dark:text-red-400'
                      : rec.direction === 'incoming'
                      ? 'bg-sky-500/12 text-sky-600 dark:text-sky-400'
                      : 'bg-emerald-500/12 text-emerald-600 dark:text-emerald-400'
                  }`}
                >
                  {isMissed ? (
                    <PhoneMissed size={17} />
                  ) : rec.direction === 'incoming' ? (
                    <PhoneIncoming size={17} />
                  ) : (
                    <PhoneOutgoing size={17} />
                  )}
                </div>

                <div className="min-w-0 flex-1">
                  <div
                    className={`text-sm font-medium truncate ${
                      isMissed ? 'text-red-600 dark:text-red-400' : 'text-zinc-900 dark:text-zinc-100'
                    }`}
                  >
                    {rec.name}
                  </div>
                  <div className="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-zinc-500 dark:text-zinc-400 tabular-nums">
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

                <button
                  type="button"
                  onClick={() =>
                    onCallback(
                      rec.number,
                      rec.name,
                      isMissed ? 'Missed Callback' : 'Recent Calls',
                      matched,
                      rec.direction === 'incoming' || rec.direction === 'missed' ? rec.simUsed : undefined
                    )
                  }
                  className="h-9 px-3.5 rounded-lg border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-200/70 dark:hover:bg-zinc-800 text-zinc-800 dark:text-zinc-100 text-xs font-medium flex items-center gap-1.5 transition-colors whitespace-nowrap shrink-0"
                >
                  <PhoneCall size={14} />
                  Call back
                </button>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
