// Plays animation frames that were computed in Python. No astronomy here.
(function () {
  "use strict";

  const FRAME_MS = 80;
  const player = { frames: [], index: 0, run: null };
  let pointerDown = false;

  // Redrawing while the user drags would cancel the camera movement
  window.addEventListener("pointerdown", (event) => {
    pointerDown = Boolean(event.target.closest && event.target.closest("#view3d"));
    if (pointerDown && plot()) {
      // Dash copies layout changes back into the figure and redraws it, which
      // can undo a drag. The camera is kept by currentCameras() instead.
      plot().removeAllListeners("plotly_relayout");
    }
  }, true);
  for (const name of ["pointerup", "pointercancel", "mouseup"]) {
    window.addEventListener(name, () => { pointerDown = false; }, true);
  }
  // Not captured: losing focus on a button must not end a drag
  window.addEventListener("blur", () => { pointerDown = false; });

  const plot = () => document.querySelector("#view3d .js-plotly-plot");

  // Plotly's uirevision does not always record a drag, so every redraw is given
  // the live camera explicitly. Returns {} until the 3D scenes exist.
  function currentCameras() {
    const layout = plot() && plot()._fullLayout;
    const cameras = {};
    for (const id of ["scene", "scene2"]) {
      const scene = layout && layout[id] && layout[id]._scene;
      if (scene) cameras[id] = scene.getCamera();
    }
    return cameras;
  }

  const setLabel = (text) => {
    document.getElementById("animation-label").textContent = text;
  };

  async function draw(frame, run) {
    // One call per frame keeps the redraw short and the frame consistent.
    // Plotly skips undefined values, whereas null would delete the attribute.
    const data = {};
    for (const [key, values] of Object.entries(frame.data)) {
      data[key] = values.map((value) => (value === null ? undefined : value));
    }
    const layout = {};
    for (const [id, camera] of Object.entries(currentCameras())) {
      layout[`${id}.camera`] = camera;
    }
    await window.Plotly.update(plot(), data, layout, frame.traces);
    if (player.run === run) setLabel(frame.label);
  }

  function pause() {
    player.run = null;
  }

  function play() {
    const run = {}; // A new token invalidates any earlier loop
    player.run = run;
    const tick = async () => {
      if (player.run !== run) return;
      const start = performance.now();
      if (!pointerDown) {
        await draw(player.frames[player.index], run);
        if (player.run !== run) return;
        player.index = (player.index + 1) % player.frames.length;
      }
      setTimeout(tick, Math.max(10, FRAME_MS - (performance.now() - start)));
    };
    tick();
  }

  function stop() {
    pause();
    player.frames = [];
    player.index = 0;
    setLabel("");
  }

  window.dash_clientside = window.dash_clientside || {};
  window.dash_clientside.player = {
    // Pass a new figure from the server to the graph without moving the camera
    show: function (figure) {
      if (!figure) return window.dash_clientside.no_update;
      const layout = { ...figure.layout };
      for (const [id, camera] of Object.entries(currentCameras())) {
        layout[id] = { ...layout[id], camera };
      }
      return { ...figure, layout };
    },

    // Returns [pause button text, pause button disabled]
    // The figure itself is not an input: Dash also reports camera changes there
    control: function (data, _pause, _reset, state) {
      const triggered = window.dash_clientside.callback_context.triggered
        .map((item) => item.prop_id.split(".")[0]);
      if (triggered.includes("state") || triggered.includes("reset")) {
        stop(); // The frames no longer match the figure
      } else if (triggered.includes("frames")) {
        stop();
        if (data && JSON.stringify(data.state) === JSON.stringify(state)) {
          player.frames = data.frames;
          play();
        }
      } else if (player.frames.length) {
        if (player.run) pause(); else play();
      }
      const paused = player.frames.length > 0 && !player.run;
      return [paused ? "再開" : "一時停止", player.frames.length === 0];
    },
  };
})();
