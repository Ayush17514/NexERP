export interface RazorpaySuccessResponse {
  razorpay_payment_id: string;
  razorpay_order_id: string;
  razorpay_signature: string;
}

export class PaymentCancelledError extends Error {
  constructor() {
    super('Checkout closed — no charge was made.');
    this.name = 'PaymentCancelledError';
  }
}

interface RazorpayFailureResponse {
  error?: {
    code?: string;
    description?: string;
    reason?: string;
  };
}

interface RazorpayInstance {
  open: () => void;
  on: (event: 'payment.failed', handler: (response: RazorpayFailureResponse) => void) => void;
}

declare global {
  interface Window {
    Razorpay?: new (options: Record<string, unknown>) => RazorpayInstance;
  }
}

const RAZORPAY_SDK_URL = 'https://checkout.razorpay.com/v1/checkout.js';

function loadRazorpaySdk(): Promise<void> {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Razorpay Checkout requires a browser environment.'));
  }
  if (window.Razorpay) {
    return Promise.resolve();
  }
  return new Promise((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>(`script[src="${RAZORPAY_SDK_URL}"]`);
    if (existing) {
      existing.addEventListener('load', () => resolve(), { once: true });
      existing.addEventListener('error', () => reject(new Error('Failed to load Razorpay Checkout SDK.')), { once: true });
      return;
    }
    const script = document.createElement('script');
    script.src = RAZORPAY_SDK_URL;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error('Failed to load Razorpay Checkout SDK.'));
    document.head.appendChild(script);
  });
}

export interface OpenRazorpayOptions {
  keyId: string;
  orderId: string;
  amountPaise: number;
  currency: string;
  name?: string;
  description?: string;
  prefillEmail?: string;
  prefillName?: string;
}

/**
 * Opens the Razorpay Standard Web Checkout modal and resolves with
 * { razorpay_payment_id, razorpay_order_id, razorpay_signature } on success.
 * Rejects cleanly on modal dismiss or payment.failed.
 */
export async function openRazorpayCheckout(
  options: OpenRazorpayOptions
): Promise<RazorpaySuccessResponse> {
  await loadRazorpaySdk();
  if (!window.Razorpay) {
    throw new Error('Razorpay Checkout SDK did not initialize.');
  }

  return new Promise<RazorpaySuccessResponse>((resolve, reject) => {
    let settled = false;
    const rzp = new window.Razorpay!({
      key: options.keyId || import.meta.env.VITE_RAZORPAY_KEY_ID,
      amount: options.amountPaise,
      currency: options.currency,
      name: options.name ?? 'NexERP',
      description: options.description ?? 'NexERP Subscription Payment',
      order_id: options.orderId,
      prefill: {
        email: options.prefillEmail ?? '',
        name: options.prefillName ?? '',
      },
      theme: {
        color: '#0F4C3A',
      },
      handler: (response: RazorpaySuccessResponse) => {
        if (!settled) {
          settled = true;
          resolve(response);
        }
      },
      modal: {
        ondismiss: () => {
          if (!settled) {
            settled = true;
            reject(new PaymentCancelledError());
          }
        },
      },
    });

    rzp.on('payment.failed', (failure) => {
      if (!settled) {
        settled = true;
        reject(new Error(failure.error?.description || 'Razorpay payment failed. Please try again.'));
      }
    });

    rzp.open();
  });
}
