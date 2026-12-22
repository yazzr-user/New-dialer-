import { useState } from 'react';
import { Phone, Search, Star } from 'lucide-react';
import { CallRouteLog, Contact } from '../types/dialer';
import { GlassButton, GlassSegmentedControl, LiquidGlassSurface } from './GlassUI';

interface ContactsViewProps {
  contacts: Contact[];
  themeMode: 'dark' | 'light';
  lowPerformanceMode: boolean;
  onCall: (number: string, name: string, entryPoint: CallRouteLog['entryPoint'], contact?: Contact) => void;
  onToggleFavorite: (id: string) => void;
  onAddContact: (name: string, number: string, label: string) => void;
}

export function ContactsView({
  contacts,
  themeMode,
  lowPerformanceMode,
  onCall,
  onToggleFavorite,
  onAddContact,
}: ContactsViewProps) {
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<'all' | 'favorites'>('all');
  const [showAdd, setShowAdd] = useState(false);
  const [newName, setNewName] = useState('');
  const [newNumber, setNewNumber] = useState('');
  const [newLabel, setNewLabel] = useState('Mobile');

  const filtered = contacts.filter((c) => {
    if (filter === 'favorites' && !c.favorite) return false;
    if (!query.trim()) return true;
    const q = query.toLowerCase();
    return c.name.toLowerCase().includes(q) || c.number.includes(q) || c.company.toLowerCase().includes(q);
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim() || !newNumber.trim()) return;
    onAddContact(newName.trim(), newNumber.trim(), newLabel);
    setNewName('');
    setNewNumber('');
    setShowAdd(false);
  };

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-950 dark:text-white">
            Contacts
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-300/75">
            All contact calls route through the central SIM manager.
          </p>
        </div>
        <GlassButton
          variant={showAdd ? 'clear' : 'tinted'}
          size="md"
          onClick={() => setShowAdd((v) => !v)}
          className="self-start sm:self-auto"
        >
          {showAdd ? 'Cancel' : 'Add Contact'}
        </GlassButton>
      </div>

      {showAdd && (
        <LiquidGlassSurface
          variant="elevated"
          cornerRadius={22}
          lowPerformanceMode={lowPerformanceMode}
          themeMode={themeMode}
          className="p-4 lg-sheet-enter"
        >
          <form onSubmit={handleSubmit} className="grid grid-cols-1 sm:grid-cols-4 gap-3">
            <input
              type="text"
              placeholder="Full name"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              className="lg-mat-recessed h-10 px-3 rounded-xl text-sm text-zinc-950 dark:text-white placeholder:text-zinc-500 focus:outline-none focus:ring-2 focus:ring-sky-400"
            />
            <input
              type="tel"
              placeholder="+91 98000 00000"
              value={newNumber}
              onChange={(e) => setNewNumber(e.target.value)}
              className="lg-mat-recessed h-10 px-3 rounded-xl text-sm font-mono tabular-nums text-zinc-950 dark:text-white placeholder:text-zinc-500 focus:outline-none focus:ring-2 focus:ring-sky-400"
            />
            <select
              value={newLabel}
              onChange={(e) => setNewLabel(e.target.value)}
              className="lg-mat-recessed h-10 px-3 rounded-xl text-sm text-zinc-950 dark:text-white bg-transparent focus:outline-none focus:ring-2 focus:ring-sky-400"
            >
              <option className="bg-zinc-900 text-white">Mobile</option>
              <option className="bg-zinc-900 text-white">Work</option>
              <option className="bg-zinc-900 text-white">Home</option>
            </select>
            <GlassButton variant="tinted" size="md" type="submit" className="h-10 rounded-xl">
              Save Contact
            </GlassButton>
          </form>
        </LiquidGlassSurface>
      )}

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="relative flex-1 max-w-md">
          <Search size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-zinc-500 dark:text-zinc-400 pointer-events-none" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by name, number, or group"
            className="lg-mat-recessed w-full h-10 pl-10 pr-3 rounded-2xl text-sm text-zinc-950 dark:text-white placeholder:text-zinc-500 focus:outline-none focus:ring-2 focus:ring-sky-400"
          />
        </div>

        <GlassSegmentedControl
          value={filter}
          onChange={setFilter}
          options={[
            { value: 'all', label: 'All Contacts' },
            { value: 'favorites', label: 'Favorites' },
          ]}
          className="self-start"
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
          {filtered.length === 0 ? (
            <div className="py-12 text-center text-sm text-zinc-500 dark:text-zinc-300/70">
              No contacts match "{query}".
            </div>
          ) : (
            filtered.map((contact) => (
              <div
                key={contact.id}
                className="px-4 py-3.5 flex items-center gap-3.5 hover:bg-black/[0.03] dark:hover:bg-white/[0.04] transition-colors"
              >
                <div
                  className="w-11 h-11 rounded-full overflow-hidden shrink-0 flex items-center justify-center font-semibold text-sm text-white ring-1 ring-white/25"
                  style={{ backgroundColor: contact.accent }}
                >
                  {contact.avatarUrl ? (
                    <img
                      src={contact.avatarUrl}
                      alt={contact.name}
                      referrerPolicy="no-referrer"
                      className="w-full h-full object-cover object-top"
                    />
                  ) : (
                    contact.initials
                  )}
                </div>

                <div className="min-w-0 flex-1">
                  <div className="font-semibold text-sm text-zinc-950 dark:text-white truncate">
                    {contact.name}
                  </div>
                  <div className="mt-0.5 flex items-center gap-2 text-xs text-zinc-600 dark:text-zinc-300/70 tabular-nums">
                    <span className="font-mono">{contact.number}</span>
                    <span aria-hidden="true">·</span>
                    <span>{contact.label}</span>
                    <span aria-hidden="true" className="hidden sm:inline">·</span>
                    <span className="hidden sm:inline truncate">{contact.company}</span>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={() => onToggleFavorite(contact.id)}
                    aria-label={contact.favorite ? 'Remove favorite' : 'Add favorite'}
                    className="lg-spring-press w-9 h-9 rounded-full flex items-center justify-center hover:bg-black/[0.06] dark:hover:bg-white/[0.09] transition-colors"
                  >
                    <Star
                      size={16}
                      className={contact.favorite ? 'fill-amber-400 text-amber-400' : 'text-zinc-400'}
                    />
                  </button>
                  <GlassButton
                    variant="success"
                    size="sm"
                    onClick={() => onCall(contact.number, contact.name, 'Contacts', contact)}
                    className="rounded-full h-9 px-3.5"
                  >
                    <Phone size={14} />
                    Call
                  </GlassButton>
                </div>
              </div>
            ))
          )}
        </div>
      </LiquidGlassSurface>
    </div>
  );
}
