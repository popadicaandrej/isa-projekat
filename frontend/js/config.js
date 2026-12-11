// Podešavanja frontenda.
// MOCK: true  -> frontend radi bez backend-a, sa izmišljenim podacima (js/mock.js).
// MOCK: false -> svi pozivi idu na pravi backend na API_BASE.
export const CONFIG = {
  MOCK: false,
  API_BASE: "/api",
  // Grafana se servira iza Nginx-a na /grafana/ (vidi docs/API.md)
  GRAFANA_URL: "/grafana",
  GRAFANA_DASHBOARD_UID: "production",
  PAGE_SIZE: 12,
};
