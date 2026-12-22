import { CallRouteLog, SimId, SimPolicy, SimSlot } from '../types/dialer';

const EMERGENCY_NUMBERS = new Set(['112', '911', '100', '101', '102', '108', '999']);

export function isEmergencyNumber(rawNumber: string): boolean {
  const digits = rawNumber.replace(/\D/g, '');
  return EMERGENCY_NUMBERS.has(digits);
}

export interface RouteRequest {
  destinationNumber: string;
  destinationName: string;
  entryPoint: CallRouteLog['entryPoint'];
  policy: SimPolicy;
  sims: SimSlot[];
  incomingSim?: SimId; // Audited ONLY to confirm it never overrides configured default SIM
}

export interface RouteResult {
  allowed: boolean;
  needsSelection: boolean;
  resolvedSim?: SimId | 'emergency';
  accountHandle?: string;
  errorMessage?: string;
  log: CallRouteLog;
}

/**
 * Central Outgoing Call Routing Manager.
 * Single source of truth used by Dialpad, Contacts, Recents, Missed Callbacks,
 * Notification Actions, and Favorites.
 *
 * Guarantees:
 * 1. Never allows incomingSim to override configured default SIM policy.
 * 2. Never silently falls back to SIM 1 if SIM 2 is configured and unavailable.
 * 3. Always preserves emergency call routing.
 */
export function resolveOutgoingRoute(req: RouteRequest): RouteResult {
  const now = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  const baseLog = {
    id: `route_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    timestamp: now,
    destinationNumber: req.destinationNumber,
    destinationName: req.destinationName || req.destinationNumber,
    entryPoint: req.entryPoint,
    configuredPolicy: req.policy,
    incomingSim: req.incomingSim,
  };

  if (isEmergencyNumber(req.destinationNumber)) {
    const log: CallRouteLog = {
      ...baseLog,
      entryPoint: 'Emergency',
      resolvedSim: 'emergency',
      accountHandle: 'android.telecom/EMERGENCY_BYPASS',
      status: 'emergency_bypass',
      reason: 'Emergency number bypasses custom SIM policy.',
    };
    return { allowed: true, needsSelection: false, resolvedSim: 'emergency', accountHandle: log.accountHandle, log };
  }

  if (req.policy === 'ask') {
    const log: CallRouteLog = {
      ...baseLog,
      status: 'prompted',
      reason: req.incomingSim
        ? `Policy is Ask Every Time. Ignored incoming ${req.incomingSim.toUpperCase()} tag and requested user choice.`
        : 'Policy is Ask Every Time. Prompted user to choose an active SIM.',
    };
    return { allowed: false, needsSelection: true, log };
  }

  const targetSlot = req.sims.find((s) => s.id === req.policy);
  if (!targetSlot || !targetSlot.available) {
    const label = targetSlot ? `${targetSlot.label} (${targetSlot.carrier})` : req.policy.toUpperCase();
    const errorMessage = `${label} is currently unavailable. Call blocked to prevent silent fallback to another SIM.`;
    const log: CallRouteLog = {
      ...baseLog,
      status: 'blocked_unavailable',
      reason: errorMessage,
    };
    return { allowed: false, needsSelection: false, errorMessage, log };
  }

  const overrideNote =
    req.incomingSim && req.incomingSim !== targetSlot.id
      ? ` Ignored incoming ${req.incomingSim.toUpperCase()} metadata per central policy.`
      : '';

  const log: CallRouteLog = {
    ...baseLog,
    resolvedSim: targetSlot.id,
    accountHandle: targetSlot.accountHandle,
    status: 'routed',
    reason: `Routed via configured default ${targetSlot.label} (${targetSlot.carrier}).${overrideNote}`,
  };

  return {
    allowed: true,
    needsSelection: false,
    resolvedSim: targetSlot.id,
    accountHandle: targetSlot.accountHandle,
    log,
  };
}
