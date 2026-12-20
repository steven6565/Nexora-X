const express = require("express");
const cors = require("cors");

const app = express();
app.use(cors());
app.use(express.json());

const PORT = process.env.PORT || 8080;

// In-memory demo config (replace with Firestore Admin SDK or Postgres in production)
let appConfig = {
  maintenanceMode: false,
  minSupportedVersion: "1.0.0",
  latestTag: "v1.0.0-beta.1",
  announcement: "Welcome to Nexora X v1.0.0"
};

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "nexora-x-backend", version: "1.0.0" });
});

app.get("/api/config", (_req, res) => {
  res.json(appConfig);
});

app.post("/api/config", (req, res) => {
  const token = req.headers["x-admin-token"];
  if (!process.env.ADMIN_API_TOKEN || token !== process.env.ADMIN_API_TOKEN) {
    return res.status(401).json({ error: "Unauthorized" });
  }
  appConfig = {
    maintenanceMode: Boolean(req.body.maintenanceMode),
    minSupportedVersion: String(req.body.minSupportedVersion || appConfig.minSupportedVersion),
    latestTag: String(req.body.latestTag || appConfig.latestTag),
    announcement: String(req.body.announcement || "")
  };
  return res.json({ updated: true, config: appConfig });
});

app.listen(PORT, () => console.log(`Nexora X backend listening on :${PORT}`));
