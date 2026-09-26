import express from 'express';
import cors from 'cors';
import dotenv from 'dotenv';
import { PrismaClient } from '@prisma/client';

dotenv.config();

const app = express();
const prisma = new PrismaClient();
const port = process.env.PORT || 3000;

app.use(cors());
app.use(express.json());

app.get('/health', async (req, res) => {
  try {
    // Test DB connection
    await prisma.$queryRaw`SELECT 1`;
    res.json({ status: 'Backend OK', db: 'Connected' });
  } catch (error) {
    res.status(500).json({ status: 'Backend Error', db: 'Disconnected', error: String(error) });
  }
});

app.listen(port, () => {
  console.log(`Server is running on port ${port}`);
});
