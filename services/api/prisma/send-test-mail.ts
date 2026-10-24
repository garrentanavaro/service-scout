import 'dotenv/config';
import { MailService, mailMode } from '../src/services/mail.service';

/**
 * Checks the email setup in .env: `npm run mail:test -- you@example.com` sends a sample reset-code
 * email (code 123456) the way the API would, and says whether it went out.
 */
async function main() {
  const to = process.argv[2];
  if (!to || !to.includes('@')) {
    console.error('Usage: npm run mail:test -- you@example.com');
    process.exit(1);
  }
  const mode = mailMode();
  if (mode === 'none') {
    console.error('No email setup: fill in SMTP_HOST (and the other SMTP_ values) or MAIL_ETHEREAL=true in .env.');
    process.exit(1);
  }
  console.log(`Sending a sample email to ${to} through ${mode === 'smtp' ? process.env.SMTP_HOST : 'Ethereal'}...`);
  const sent = await MailService.send(MailService.passwordResetCode(to, 'there', '123456', 10));
  console.log(sent ? 'Sent. Check the inbox (or the Ethereal preview link above).' : 'Not sent; the reason is above.');
  process.exit(sent ? 0 : 1);
}

main();
