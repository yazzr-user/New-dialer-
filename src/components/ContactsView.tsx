import { useState } from 'react';
import { Phone, Search, Star } from 'lucide-react';
import { CallRouteLog, Contact } from '../types/dialer';

interface ContactsViewProps {
  contacts: Contact[];
  onCall: (number: string, name: string, entryPoint: CallRouteLog['entryPoint'], contact?: Contact) => void;
  onToggleFavorite: (id: string) => void;
  onAddContact: (name: string, number: string, label: string) => void;
}

export function ContactsView({ contacts, onCall, onToggleFavorite, onAddContact }: ContactsViewProps) {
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
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-8">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-6 border-b border-zinc-200 dark:border-zinc-800/80">
        <div>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50">
            Contacts
          </h1>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            All contact calls route through the single central SIM manager.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd((v) => !v)}
          className="h-10 px-4 rounded-lg bg-sky-600 hover:bg-sky-500 text-white text-sm font-medium transition-colors whitespace-nowrap shrink-0 self-start sm:self-auto"
        >
          {showAdd ? 'Cancel' : 'Add Contact'}
        </button>
      </div>

      {showAdd && (
        <form
          onSubmit={handleSubmit}
          className="mt-5 p-4 rounded-xl bg-white dark:bg-[#111722] border border-zinc-200 dark:border-zinc-800 grid grid-cols-1 sm:grid-cols-4 gap-3"
        >
          <input
            type="text"
            placeholder="Full name"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            className="h-10 px-3 rounded-lg bg-zinc-50 dark:bg-zinc-900/70 border border-zinc-200 dark:border-zinc-700 text-sm text-zinc-900 dark:text-zinc-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
          />
          <input
            type="tel"
            placeholder="+91 98000 00000"
            value={newNumber}
            onChange={(e) => setNewNumber(e.target.value)}
            className="h-10 px-3 rounded-lg bg-zinc-50 dark:bg-zinc-900/70 border border-zinc-200 dark:border-zinc-700 text-sm font-mono tabular-nums text-zinc-900 dark:text-zinc-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
          />
          <select
            value={newLabel}
            onChange={(e) => setNewLabel(e.target.value)}
            className="h-10 px-3 rounded-lg bg-zinc-50 dark:bg-zinc-900/70 border border-zinc-200 dark:border-zinc-700 text-sm text-zinc-900 dark:text-zinc-100"
          >
            <option>Mobile</option>
            <option>Work</option>
            <option>Home</option>
          </select>
          <button
            type="submit"
            className="h-10 px-4 rounded-lg bg-zinc-900 dark:bg-zinc-100 text-white dark:text-zinc-900 text-sm font-medium"
          >
            Save Contact
          </button>
        </form>
      )}

      <div className="mt-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="relative flex-1 max-w-md">
          <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-zinc-400" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by name, number, or group"
            className="w-full h-10 pl-9 pr-3 rounded-lg bg-white dark:bg-[#111722] border border-zinc-200 dark:border-zinc-800 text-sm text-zinc-900 dark:text-zinc-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
          />
        </div>
        <div className="flex items-center gap-1 p-1 rounded-lg bg-zinc-200/70 dark:bg-zinc-900 self-start">
          {(['all', 'favorites'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setFilter(tab)}
              className={`px-3 py-1.5 rounded-md text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                filter === tab
                  ? 'bg-white dark:bg-zinc-800 text-zinc-900 dark:text-zinc-50 shadow-sm'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              {tab === 'all' ? 'All Contacts' : 'Favorites'}
            </button>
          ))}
        </div>
      </div>

      <div className="mt-5 divide-y divide-zinc-200 dark:divide-zinc-800/80 border-t border-b border-zinc-200 dark:border-zinc-800/80">
        {filtered.length === 0 ? (
          <div className="py-12 text-center text-sm text-zinc-500 dark:text-zinc-400">
            No contacts match "{query}".
          </div>
        ) : (
          filtered.map((contact) => (
            <div
              key={contact.id}
              className="py-3.5 px-2 flex items-center gap-4 hover:bg-zinc-100/70 dark:hover:bg-white/[0.025] transition-colors"
            >
              <div
                className="w-11 h-11 rounded-full overflow-hidden shrink-0 flex items-center justify-center font-semibold text-sm text-white"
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
                <div className="font-medium text-sm text-zinc-900 dark:text-zinc-100 truncate">
                  {contact.name}
                </div>
                <div className="mt-0.5 flex items-center gap-2 text-xs text-zinc-500 dark:text-zinc-400 tabular-nums">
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
                  className="w-9 h-9 rounded-lg flex items-center justify-center text-zinc-400 hover:bg-zinc-200/70 dark:hover:bg-zinc-800 transition-colors"
                >
                  <Star
                    size={16}
                    className={contact.favorite ? 'fill-amber-400 text-amber-400' : ''}
                  />
                </button>
                <button
                  type="button"
                  onClick={() => onCall(contact.number, contact.name, 'Contacts', contact)}
                  className="h-9 px-3.5 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-medium flex items-center gap-1.5 transition-colors whitespace-nowrap shrink-0"
                >
                  <Phone size={14} />
                  Call
                </button>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
