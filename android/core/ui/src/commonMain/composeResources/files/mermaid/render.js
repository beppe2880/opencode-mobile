// Renders Mermaid sources to PNG images for the app, one request at a time.
// The app calls window.ocRender and gets the result through the OcMermaid bridge:
// done(id, base64Png, scale) or fail(id, message).
(function () {
  "use strict";

  let counter = 0;

  function svgSize(svg) {
    const box = svg.viewBox && svg.viewBox.baseVal;
    if (box && box.width > 0 && box.height > 0) return { width: box.width, height: box.height };
    const width = parseFloat(svg.getAttribute("width"));
    const height = parseFloat(svg.getAttribute("height"));
    if (width > 0 && height > 0) return { width, height };
    throw new Error("The diagram has no size");
  }

  function loadImage(url) {
    return new Promise((resolve, reject) => {
      const image = new Image();
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error("The diagram could not be drawn"));
      image.src = url;
    });
  }

  // The SVG drawn on a canvas [scale] times its size, within [maxPixels] and [maxSide].
  async function rasterize(markup, scale, maxPixels, maxSide) {
    const doc = new DOMParser().parseFromString(markup, "image/svg+xml");
    const svg = doc.documentElement;
    if (svg.nodeName !== "svg") throw new Error("Not an SVG");
    const { width, height } = svgSize(svg);
    svg.setAttribute("width", String(width));
    svg.setAttribute("height", String(height));
    svg.style.removeProperty("max-width");
    const fit = Math.min(scale, Math.sqrt(maxPixels / (width * height)), maxSide / width, maxSide / height);
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(width * fit));
    canvas.height = Math.max(1, Math.round(height * fit));
    const xml = new XMLSerializer().serializeToString(svg);
    const image = await loadImage("data:image/svg+xml;charset=utf-8," + encodeURIComponent(xml));
    canvas.getContext("2d").drawImage(image, 0, 0, canvas.width, canvas.height);
    const png = canvas.toDataURL("image/png");
    return { png: png.substring(png.indexOf(",") + 1), scale: canvas.width / width };
  }

  window.ocRender = async function (id, source, config, scale, maxPixels, maxSide) {
    const elementId = "oc-mermaid-" + ++counter;
    try {
      mermaid.initialize(Object.assign({ startOnLoad: false, securityLevel: "strict", suppressErrorRendering: true }, config));
      const { svg } = await mermaid.render(elementId, source);
      const result = await rasterize(svg, scale, maxPixels, maxSide);
      OcMermaid.done(String(id), result.png, String(result.scale));
    } catch (e) {
      OcMermaid.fail(String(id), String((e && e.message) || e));
    } finally {
      for (const leftover of document.querySelectorAll("#" + elementId + ", #d" + elementId)) leftover.remove();
    }
  };

  OcMermaid.ready();
})();
