import dotenv from 'dotenv';

dotenv.config();

// Imported after dotenv so every module sees .env
import app from './app';

const port = process.env.PORT || 4000;

app.listen(Number(port), '0.0.0.0', () => {
  console.log(`Server is running on port ${port} (0.0.0.0)`);
});
