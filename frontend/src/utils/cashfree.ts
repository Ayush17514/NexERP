type CashfreeInstance = {
  checkout: (options: {
    paymentSessionId: string;
    redirectTarget?: '_self' | '_blank' | '_modal';
  }) => Promise<{ error?: { message?: string }; paymentDetails?: unknown } | void>;
};

declare global {
  interface Window {
    Cashfree?: (config: { mode: 'sandbox' | 'production' }) => CashfreeInstance;
  }
}

const CASHFREE_SDK_URL = 'https://sdk.cashfree.com/js/v3/cashfree.js';

function loadCashfreeSdk(): Promise<void> {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Cashfree SDK requires a browser environment.'));
  }
  if (window.Cashfree) {
    return Promise.resolve();
  }
  return new Promise((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>(`script[src="${CASHFREE_SDK_URL}"]`);
    if (existing) {
      existing.addEventListener('load', () => resolve(), { once: true });
      existing.addEventListener('error', () => reject(new Error('Failed to load Cashfree Checkout SDK.')), { once: true });
      return;
    }
    const script = document.createElement('script');
    script.src = CASHFREE_SDK_URL;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error('Failed to load Cashfree Checkout SDK.'));
    document.head.appendChild(script);
  });
}

/**
 * Opens the real Cashfree hosted checkout using the backend-issued paymentSessionId.
 * Redirects back to /app/modules?cashfree_order_id=... where the backend verifies PAID status.
 */
export async function openCashfreeCheckout(
  paymentSessionId: string,
  environment: string = 'sandbox'
): Promise<void> {
  await loadCashfreeSdk();
  if (!window.Cashfree) {
    throw new Error('Cashfree SDK did not initialize.');
  }
  const mode: 'sandbox' | 'production' = environment === 'production' ? 'production' : 'sandbox';
  const cashfree = window.Cashfree({ mode });
  const result = await cashfree.checkout({
    paymentSessionId,
    redirectTarget: '_self',
  });
  if (result && result.error?.message) {
    throw new Error(result.error.message);
  }
}
