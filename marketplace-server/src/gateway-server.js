import { loadGatewayConfig } from './config.js';
import { createGatewayApp } from './gateway-app.js';

const config = loadGatewayConfig();
createGatewayApp(config).listen(config.port, () => {
  console.log(`[marketplace-gateway] listening on port ${config.port}`);
});
