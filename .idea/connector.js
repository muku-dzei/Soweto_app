import express from 'express';
import axios from 'axios';
import cors from 'cors';

const app = express();
const PORT = process.env.PORT || 5000;

// Configuration
const CORE_BASE_URL = process.env.CORE_BASE_URL || 'http://localhost:5001';
const INTERNAL_SECRET = process.env.INTERNAL_SECRET || 'core_internal_secret_key';

app.use(cors());
app.use(express.json());

// Pre-configured Axios instance to communicate with marketplace-core
const coreClient = axios.create({
  baseURL: CORE_BASE_URL,
  timeout: 5000,
  headers: {
    'Content-Type': 'application/json',
    'x-internal-secret': INTERNAL_SECRET
  }
});

// Public Endpoint: Fetch catalog/listings
app.get('/api/marketplace/items', async (req, res) => {
  try {
    const { status = 'active' } = req.query;

    // Relay request to marketplace-core
    const response = await coreClient.get('/api/internal/listings', {
      params: { status }
    });

    res.json(response.data);
  } catch (err) {
    handleUpstreamError(err, res, 'fetching listings');
  }
});

// Public Endpoint: Get a specific listing
app.get('/api/marketplace/items/:id', async (req, res) => {
  try {
    const response = await coreClient.get(`/api/internal/listings/${req.params.id}`);
    res.json(response.data);
  } catch (err) {
    handleUpstreamError(err, res, 'fetching listing details');
  }
});

// Public Endpoint: Create listing
app.post('/api/marketplace/items', async (req, res) => {
  try {
    const { title, price, sellerId } = req.body;

    // Validate incoming public request early at the gateway level
    if (!title || price === undefined || !sellerId) {
      return res.status(400).json({
        success: false,
        error: 'title, price, and sellerId are required fields.'
      });
    }

    // Forward the sanitized payload downstream to marketplace-core
    const response = await coreClient.post('/api/internal/listings', {
      title,
      price,
      sellerId
    });

    res.status(201).json(response.data);
  } catch (err) {
    handleUpstreamError(err, res, 'creating listing');
  }
});

// Centralized error handler for downstream calls
function handleUpstreamError(err, res, actionDescription) {
  if (err.response) {
    // Downstream core responded with an HTTP error status (4xx/5xx)
    return res.status(err.response.status).json(err.response.data);
  }
  if (err.code === 'ECONNREFUSED') {
    // Marketplace Core is unreachable
    return res.status(503).json({
      success: false,
      error: 'Marketplace Core service is temporarily unavailable.'
    });
  }
  // Generic network or timeout error
  return res.status(500).json({
    success: false,
    error: `An error occurred while ${actionDescription}.`
  });
}

app.listen(PORT, () => {
  console.log(`[connector] Gateway running on http://localhost:${PORT}`);
});
