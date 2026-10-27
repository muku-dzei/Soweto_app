import { randomUUID } from 'node:crypto';

function normalize(input, id = `item-${randomUUID()}`) {
  const title = typeof input.title === 'string' ? input.title.trim() : '';
  const sellerId = typeof input.sellerId === 'string' ? input.sellerId.trim() : '';
  const price = typeof input.price === 'number' ? Math.round(input.price * 100) / 100 : Number.NaN;
  if (title.length < 2 || title.length > 120 || !sellerId || !Number.isFinite(price) || price <= 0) {
    const error = new Error('title, positive price, and sellerId are required');
    error.code = 'INVALID_LISTING';
    throw error;
  }
  return {
    id,
    title,
    price,
    status: input.status ?? 'active',
    sellerId,
    createdAt: input.createdAt ?? new Date().toISOString()
  };
}

export function createListingStore(seed = []) {
  const listings = seed.map(item => normalize(item, item.id));
  return {
    list(status) {
      return status ? listings.filter(item => item.status === status) : [...listings];
    },
    find(id) {
      return listings.find(item => item.id === id);
    },
    create(input) {
      const listing = normalize(input);
      listings.push(listing);
      return listing;
    }
  };
}
