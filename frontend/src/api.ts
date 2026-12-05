import type { CurrentUser, Entry, EntryType, ImportResult, Mortgage, Rate, RepaymentType, Summary } from './types';

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

let onUnauthorized: () => void = () => {};

// The access token from login. Kept in localStorage so a page reload stays logged in; any script running on
// this page can read it, which is the trade-off against an HttpOnly cookie.
const TOKEN_KEY = 'mortgage-tracker.token';

function readToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

function writeToken(token: string | null) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else localStorage.removeItem(TOKEN_KEY);
  } catch {
    // storage unavailable (private mode): the token just won't survive a reload
  }
}

export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T | null> {
  const headers: Record<string, string> = {};
  if (init.body && !(init.body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
  }
  const token = readToken();
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const res = await fetch(`/api${path}`, { ...init, headers });

  if (res.status === 401 && path !== '/auth/login') {
    // Missing, expired or invalid token: forget it and show the login screen.
    writeToken(null);
    onUnauthorized();
  }
  if (!res.ok) {
    let message = res.status === 401 ? 'Invalid username or password' : `Request failed (${res.status})`;
    try {
      const body = await res.json();
      message = body.detail ?? body.message ?? message;
    } catch {
      // no JSON body
    }
    throw new ApiError(res.status, message);
  }
  if (res.status === 204) {
    return null;
  }
  return res.json() as Promise<T>;
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });

export interface MortgageInput {
  propertyPrice: number;
  deposit: number;
  mortgageAmount: number;
  termYears: number;
  startDate: string;
  paymentDay: number;
  repaymentType: RepaymentType;
  initialRate?: number;
}

export interface EntryInput {
  date: string;
  totalPayment: number;
  rent: number;
  equity: number;
  type: EntryType;
  note?: string;
}

interface LoginResponse {
  username: string;
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export const api = {
  hasToken: () => readToken() !== null,
  me: () => request<CurrentUser>('/auth/me'),
  login: async (username: string, password: string) => {
    const res = await request<LoginResponse>('/auth/login', json('POST', { username, password }));
    writeToken(res!.accessToken);
    return res!;
  },
  // Tokens are stateless, so there's nothing to tell the server: forgetting the token logs out.
  logout: () => writeToken(null),

  mortgage: () => request<Mortgage>('/mortgage'),
  saveMortgage: (m: MortgageInput) => request<Mortgage>('/mortgage', json('PUT', m)),

  rates: async () => (await request<Rate[]>('/rates')) ?? [],
  addRate: (rate: number, effectiveFrom: string) => request<Rate>('/rates', json('POST', { rate, effectiveFrom })),
  deleteRate: (id: number) => request<void>(`/rates/${id}`, { method: 'DELETE' }),

  entries: async () => (await request<Entry[]>('/entries')) ?? [],
  createEntry: (e: EntryInput) => request<Entry>('/entries', json('POST', e)),
  updateEntry: (id: number, e: EntryInput) => request<Entry>(`/entries/${id}`, json('PUT', e)),
  deleteEntry: (id: number) => request<void>(`/entries/${id}`, { method: 'DELETE' }),
  importEntries: (file: File) => {
    const body = new FormData();
    body.append('file', file);
    return request<ImportResult>('/entries/import', { method: 'POST', body });
  },

  summary: () => request<Summary>('/summary'),
};
