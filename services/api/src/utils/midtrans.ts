import crypto from 'crypto';

/**
 * Minimal Midtrans client: Snap (create the payment page), the Status API, and the
 * notification signature check. Keys come from .env; sandbox unless MIDTRANS_IS_PRODUCTION=true.
 */
const serverKey = () => process.env.MIDTRANS_SERVER_KEY ?? '';
export const isProduction = () => process.env.MIDTRANS_IS_PRODUCTION === 'true';
export const isConfigured = () => serverKey().length > 0;

const snapUrl = () => (isProduction() ? 'https://app.midtrans.com' : 'https://app.sandbox.midtrans.com') + '/snap/v1/transactions';
const apiUrl = () => (isProduction() ? 'https://api.midtrans.com' : 'https://api.sandbox.midtrans.com') + '/v2';
const authHeader = () => 'Basic ' + Buffer.from(serverKey() + ':').toString('base64');

export type MidtransResult = 'PAID' | 'PENDING' | 'FAILED';

/** Where the Snap page goes when the customer is done: back into the Android app. */
const FINISH_URL = process.env.MIDTRANS_FINISH_URL || 'servicescout://payment/finish';

export interface SnapRequest {
  orderId: string;
  amount: number; // whole rupiah
  itemName: string;
  customer: { name: string; email: string; phone?: string | null };
}

export async function createSnapTransaction(req: SnapRequest): Promise<{ token: string; redirect_url: string }> {
  const res = await fetch(snapUrl(), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: authHeader() },
    body: JSON.stringify({
      transaction_details: { order_id: req.orderId, gross_amount: req.amount },
      item_details: [{ id: 'service', price: req.amount, quantity: 1, name: req.itemName.slice(0, 50) }],
      customer_details: { first_name: req.customer.name, email: req.customer.email, phone: req.customer.phone ?? undefined },
      // After paying, Midtrans sends the customer back into the app (deep link handled by MainActivity)
      callbacks: { finish: FINISH_URL },
    }),
  });
  const body: any = await res.json().catch(() => ({}));
  if (!res.ok || !body.redirect_url) {
    console.error('Midtrans Snap error', res.status, body);
    throw { code: 'PAYMENT_PROVIDER_ERROR', message: 'Could not start the payment. Try again.' };
  }
  return body;
}

/** The transaction as Midtrans sees it; status_code 404 means the customer hasn't picked a method yet. */
export async function getStatus(orderId: string): Promise<any> {
  const res = await fetch(`${apiUrl()}/${encodeURIComponent(orderId)}/status`, {
    headers: { Accept: 'application/json', Authorization: authHeader() },
  });
  return res.json().catch(() => ({}));
}

/** Notifications are signed with SHA-512(order_id + status_code + gross_amount + server key). */
export function isValidSignature(n: { order_id?: string; status_code?: string; gross_amount?: string; signature_key?: string }): boolean {
  if (!n.order_id || !n.status_code || !n.gross_amount || !n.signature_key) return false;
  const expected = crypto.createHash('sha512').update(n.order_id + n.status_code + n.gross_amount + serverKey()).digest('hex');
  return expected === n.signature_key;
}

/** Midtrans transaction_status (+ fraud_status for cards) → our payment status. */
export function resultOf(status: any): MidtransResult {
  const ts = status?.transaction_status;
  if (ts === 'settlement') return 'PAID';
  if (ts === 'capture') return status?.fraud_status === 'challenge' ? 'PENDING' : 'PAID';
  if (ts === 'deny' || ts === 'cancel' || ts === 'expire' || ts === 'failure') return 'FAILED';
  return 'PENDING';
}

/** Midtrans payment_type → the method we show (QRIS, EWALLET, TRANSFER, CARD, OTHER). */
export function methodOf(paymentType?: string): string | null {
  if (!paymentType) return null;
  if (paymentType === 'qris') return 'QRIS';
  if (['gopay', 'shopeepay', 'dana', 'ovo', 'linkaja'].includes(paymentType)) return 'EWALLET';
  if (['bank_transfer', 'echannel', 'permata', 'bca_klikpay', 'cimb_clicks', 'bri_epay', 'danamon_online'].includes(paymentType)) return 'TRANSFER';
  if (paymentType === 'credit_card') return 'CARD';
  return 'OTHER';
}
