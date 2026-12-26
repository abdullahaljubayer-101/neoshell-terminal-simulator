const status = document.querySelector("#status");
const app = document.querySelector("#app");

// The site can live in a subfolder, so find the JAR next to this page.
const folder = "/app" + new URL(".", location.href).pathname;

// Change the loading message when the first Java window opens.
new MutationObserver((_, observer) => {
  if (!app.querySelector(".cjTitleBar")?.checkVisibility({ visibilityProperty: true })) return;
  status.textContent = "Ready. Pick a terminal, then type.";
  observer.disconnect();
}).observe(app, { attributes: true, childList: true, subtree: true });

try {
  await cheerpjInit({ version: 17, status: "none" });
  cheerpjCreateDisplay(960, 690, app);
  await cheerpjRunJar(folder + "neoshell.jar");
  status.textContent = "NeoShell is closed. Reload the page to start again.";
} catch (error) {
  status.textContent = "The demo could not start. Please reload the page.";
  console.error(error);
}
