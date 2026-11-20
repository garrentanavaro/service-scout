// Vercel serverless entry: the whole Express app (built into dist/ by "vercel-build") as one function
module.exports = require('../dist/app').default;
