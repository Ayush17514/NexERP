export const USD_EXCHANGE_RATES: Record<string, number> = {
  USD: 1,
  INR: 85,
  EUR: 0.92,
  GBP: 0.79,
};

export function convertFromUsd(usdAmount: number | string, currency: string = 'USD'): number {
  const numeric = typeof usdAmount === 'string' ? Number(usdAmount) : usdAmount;
  const safe = Number.isFinite(numeric) ? numeric : 0;
  const rate = USD_EXCHANGE_RATES[currency.toUpperCase()] ?? 1;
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
 * converted into the tenant's selected billing currency.
 */
export function formatUsdInCurrency(
  usdAmount: number | string,
  currency: string = 'USD'
): string {
  return formatMoney(convertFromUsd(usdAmount, currency), currency);
}
