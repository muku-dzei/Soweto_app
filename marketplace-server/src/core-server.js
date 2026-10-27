import { loadCoreConfig } from './config.js';
import { createCoreApp } from './core-app.js';
import { createListingStore } from './listing-store.js';

const config = loadCoreConfig();
const store = createListingStore([
  { id: 'item-101', title: 'Fresh tomatoes', price: 25, status: 'active', sellerId: 'demo-seller-1' },
  { id: 'item-102', title: 'Handwoven basket', price: 180, status: 'active', sellerId: 'demo-seller-2' }
]);

createCoreApp({ internalSecret: config.internalSecret, store }).listen(config.port, '127.0.0.1', () => {
  console.log(`[marketplace-core] listening on 127.0.0.1:${config.port}`);
});
