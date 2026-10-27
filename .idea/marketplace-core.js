import express from 'express';

const app = express();
const PORT = process.env.PORT || 5001;
const INTERNAL_SECRET = process.env.INTERNAL_SECRET || 'core_internal_secret_key';

app.use(express.json());

// Security middleware: Ensure only authorized internal services can call the core
const requireInternalAuth = (req, res, next) => {
  const secret = req.headers['x-internal-secret'];
  if (secret !== INTERNAL_SECRET) {
    return res.status(403).json({ error: 'Access denied: Invalid internal secret.' });
  }
  next();
};

app.use(requireInternalAuth);

// In-memory data store
const listings = [
  { id: 'item_101', title: 'Calculus Textbook', price: 25.0, status: 'active', sellerId: 'user_01' },
  { id: 'item_102', title: 'Scientific Calculator', price: 15.0, status: 'active', sellerId: 'user_02' }
];

// Health check
app.get('/health', (req, res) => {
  res.json({ status: 'healthy', service: 'marketplace-core' });
});

// GET: Retrieve all active listings
app.get('/api/internal/listings', (req, res) => {
  const { status } = req.query;
  const filtered = status ? listings.filter(l => l.status === status) : listings;
  res.json({ success: true, count: filtered.length, data: filtered });
});

// GET: Retrieve single listing by ID
app.get('/api/internal/listings/:id', (req, res) => {
  const item = listings.find(l => l.id === req.params.id);
  if (!item) {
    return res.status(404).json({ success: false, error: 'Listing not found' });
  }
  res.json({ success: true, data: item });
});

// POST: Create a new marketplace listing
app.post('/api/internal/listings', (req, res) => {
  const { title, price, sellerId } = req.body;

  if (!title || price == null || !sellerId) {
    return res.status(400).json({ success: false, error: 'Missing required listing fields.' });
  }

  const newListing = {
    id: `item_${Date.now()}`,
    title,
    price: Number(price),
    status: 'active',
    sellerId,
    createdAt: new Date().toISOString()
  };

  listings.push(newListing);
  res.status(201).json({ success: true, data: newListing });
});

app.listen(PORT, () => {
  console.log(`[marketplace-core] Running internally on http://localhost:${PORT}`);
});
