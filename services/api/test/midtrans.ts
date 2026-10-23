import crypto from 'crypto';
import { vi } from 'vitest';
import { createSnapTransaction, getStatus } from '../src/utils/midtrans';

/**
 * Stand-in for Midtrans. Test files mock '../src/utils/midtrans' (see payment.test.ts), and this
 * decides what the mocked Snap and Status API answer. Nothing goes over the network.
 */
export const midtrans = {
  /** transaction_status the Status API reports for every order, e.g. 'pending' or 'settlement'. */
  status: 'pending',
  paymentType: 'qris',

  reset() {
    this.status = 'pending';
    vi.mocked(createSnapTransaction).mockReset().mockImplementation(async req => ({
      token: `token-${req.orderId}`,
      redirect_url: `https://app.sandbox.midtrans.com/snap/v4/redirection/${req.orderId}`,
    }));
    vi.mocked(getStatus).mockReset().mockImplementation(async orderId => ({
      order_id: orderId, status_code: '200', transaction_status: this.status, payment_type: this.paymentType,
    }));
  },

  /** A notification body signed like Midtrans does, with the test server key. */
  notification(orderId: string, grossAmount: string, body: object = {}) {
    const statusCode = '200';
    const signature = crypto.createHash('sha512').update(orderId + statusCode + grossAmount + process.env.MIDTRANS_SERVER_KEY).digest('hex');
    return { order_id: orderId, status_code: statusCode, gross_amount: grossAmount, signature_key: signature, ...body };
  },
};
