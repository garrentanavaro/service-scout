import dotenv from 'dotenv';

dotenv.config();

// Imported after dotenv so every module sees .env
import app from './app';
import { PushService } from './services/push.service';

const port = process.env.PORT || 4000;

app.listen(Number(port), '0.0.0.0', () => {
  console.log(`Server is running on port ${port} (0.0.0.0)`);
  console.log(PushService.enabled ? 'Push notifications are on' : 'Push notifications are off (no firebase-service-account.json)');
});

// Safety net for anything a request didn't flush (a restart in between, a seed script)
setInterval(() => { void PushService.flush(); }, 15_000).unref();
