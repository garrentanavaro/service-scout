import nodemailer, { Transporter } from 'nodemailer';

/**
 * Sends ServiceScout's emails. Which way, from .env:
 *  - SMTP_HOST (+ SMTP_PORT, SMTP_USER, SMTP_PASS, SMTP_SECURE): a real mail server (Gmail App Password, Brevo...)
 *  - MAIL_ETHEREAL=true: Ethereal, a test inbox that never delivers; each email's preview link goes to the log
 *  - neither: nothing is sent and the caller logs what it needs (local development)
 */
export type MailMode = 'smtp' | 'ethereal' | 'none';

export interface Mail { to: string; subject: string; text: string; html: string }

export const mailMode = (): MailMode =>
  process.env.SMTP_HOST ? 'smtp' : process.env.MAIL_ETHEREAL === 'true' ? 'ethereal' : 'none';

const from = () => process.env.MAIL_FROM || 'ServiceScout <no-reply@servicescout.id>';

let transporter: Promise<Transporter> | null = null;

function transport(): Promise<Transporter> {
  if (!transporter) {
    transporter = mailMode() === 'smtp'
      ? Promise.resolve(nodemailer.createTransport({
          host: process.env.SMTP_HOST,
          port: Number(process.env.SMTP_PORT || 587),
          secure: process.env.SMTP_SECURE === 'true',
          auth: process.env.SMTP_USER ? { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS } : undefined,
        }))
      // A throwaway Ethereal account, made once per server start
      : nodemailer.createTestAccount().then(account => nodemailer.createTransport({
          host: account.smtp.host, port: account.smtp.port, secure: account.smtp.secure,
          auth: { user: account.user, pass: account.pass },
        }));
    // Try again next time if it couldn't be set up
    transporter.catch(() => { transporter = null; });
  }
  return transporter;
}

const escape = (s: string) => s.replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]!));

export class MailService {
  /** Sends [mail]; false when there is no mail setup or it failed (the reason goes to the log). */
  static async send(mail: Mail): Promise<boolean> {
    if (mailMode() === 'none') return false;
    try {
      const info = await (await transport()).sendMail({ from: from(), ...mail });
      // Never the subject or body: they can hold a code
      if (mailMode() === 'ethereal') console.log(`[mail] sent to ${mail.to}, preview: ${nodemailer.getTestMessageUrl(info)}`);
      return true;
    } catch (e) {
      console.error('[mail] could not send to', mail.to, e instanceof Error ? e.message : e);
      return false;
    }
  }

  /** The 6-digit code for "Forgot password" (A5), or one an admin sent from AD7. */
  static passwordResetCode(to: string, name: string, code: string, minutes: number): Mail {
    const first = name.trim().split(/\s+/)[0] || 'there';
    return {
      to,
      subject: `${code} is your ServiceScout code`,
      text: [
        `Hi ${first},`,
        '',
        `Your code to set a new ServiceScout password is ${code}. It expires in ${minutes} minutes.`,
        '',
        "If you didn't ask for it, you can ignore this email. Your password stays the same.",
        '',
        'ServiceScout',
      ].join('\n'),
      html: `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head><body style="margin:0;background:#F3F4F1;font-family:Helvetica,Arial,sans-serif;color:#141C1B">
<table width="100%" cellpadding="0" cellspacing="0"><tr><td align="center" style="padding:32px 16px">
<table width="100%" cellpadding="0" cellspacing="0" style="max-width:440px;background:#FFFFFF;border-radius:24px;padding:32px">
<tr><td style="font-size:15px;line-height:22px">
<p style="margin:0 0 16px;font-size:18px;font-weight:bold;color:#0E5E63">ServiceScout</p>
<p style="margin:0 0 16px">Hi ${escape(first)},</p>
<p style="margin:0 0 20px">Your code to set a new password:</p>
<p style="margin:0 0 20px;font-size:32px;letter-spacing:8px;font-weight:bold">${code}</p>
<p style="margin:0 0 20px;color:#5B6664">It expires in ${minutes} minutes. If you didn't ask for it, you can ignore this email; your password stays the same.</p>
</td></tr></table></td></tr></table></body></html>`,
    };
  }
}
