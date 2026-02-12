const express = require("express");
const app = express();

app.get("/ping", (req, res) => {
  res.json({
    ok: true,
    authorization: req.header("authorization") || null,
    xApiKey: req.header("x-api-key") || null
  });
});

app.listen(8080, () => console.log("Upstream listening on :8080"));