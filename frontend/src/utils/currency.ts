export interface ExchangeRateMeta {
  base: string;
  rates: Record<string, number>;
  asOfDate: string;
  source: 'frankfurter' | 'fallback';
}

const DEFAULT_RATES: Record<string, number> = {
  USD: 1,
  INR: 85,
  EUR: 0.92,
  GBP: 0.79,
};

let currentMeta: ExchangeRateMeta = {
  base: 'USD',
  rates: { ...DEFAULT_RATES },
  asOfDate: '',
  source: 'fallback',
};

let fetchPromise: Promise<ExchangeRateMeta> | null = null;
let lastFetchedMs = 0;
const CLIENT_FX_TTL_MS = 6 * 60 * 60 * 1000; // 6 hours

export const USD_EXCHANGE_RATES: Record<string, number> = currentMeta.rates;

export function getExchangeRate(currency: string = 'USD'): number {
  const code = currency.toUpperCase();
  if (code === 'USD') return 1;
  return currentMeta.rates[code] ?? DEFAULT_RATES[code] ?? 1;
}

export function getExchangeRateMeta(): ExchangeRateMeta {
  return currentMeta;
}

/**
 * Fetches live USD exchange rates from our backend Frankfurter proxy
 * (/api/v1/billing/exchange-rates), ensuring frontend and backend always
 * display and charge the exact same rate.
 */
export function loadLiveExchangeRates(): Promise<ExchangeRateMeta> {
  if (currentMeta.source === 'frankfurter' && Date.now() - lastFetchedMs < CLIENT_FX_TTL_MS) {
    return Promise.resolve(currentMeta);
  }
  if (!fetchPromise) {
    fetchPromise = fetch('/api/v1/billing/exchange-rates')
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (data && data.rates && typeof data.rates === 'object') {
          currentMeta = {
            base: data.base || 'USD',
            rates: { ...DEFAULT_RATES, ...data.rates },
            asOfDate: data.asOfDate || '',
            source: data.source === 'frankfurter' ? 'frankfurter' : 'fallback',
          };
          lastFetchedMs = Date.now();
          Object.assign(USD_EXCHANGE_RATES, currentMeta.rates);
        }
        return currentMeta;
      })
      .catch(() => currentMeta)
      .finally(() => {
        fetchPromise = null;
      });
  }
  return fetchPromise;
}

export function convertFromUsd(usdAmount: number | string, currency: string = 'USD'): number {
  const numeric = typeof usdAmount === 'string' ? Number(usdAmount) : usdAmount;
  const safe = Number.isFinite(numeric) ? numeric : 0;
  const rate = getExchangeRate(currency);
  return Math.round(safe * rate * 100) / 100;
}

export function formatMoney(
  amount: number | string,
  currency: string = 'USD'
): string {
  const numeric = typeof amount === 'string' ? Number(amount) : amount;
  const safe = Number.isFinite(numeric) ? numeric : 0;
  const locale = currency === 'INR' ? 'en-IN' : 'en-US';
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(safe);
}

/**
 * Formats a USD-denominated catalog price (erp_modules.monthly_price)
 * converted into the tenant's selected billing currency using the live
 * cached Frankfurter rate.
 */
export function formatUsdInCurrency(
  usdAmount: number | string,
  currency: string = 'USD'
): string {
  return formatMoney(convertFromUsd(usdAmount, currency), currency);
}

/**
 * Human-readable FX rate disclosure for checkout pages.
 */
export function formatFxDisclosure(currency: string = 'USD'): string | null {
  const code = currency.toUpperCase();
  if (code === 'USD') return null;
  const rate = getExchangeRate(code).toFixed(2);
  const src = currentMeta.source === 'frankfurter' && currentMeta.asOfDate
    ? `Frankfurter ref · ${currentMeta.asOfDate}`
    : 'Reference rate';
  return `1 USD = ${rate} ${code} (${src})`;
}
