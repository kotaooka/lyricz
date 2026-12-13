(function () {
  var root = document.documentElement;
  var button = document.querySelector("[data-theme-toggle]");
  var order = ["auto", "light", "dark"];

  function stored() {
    try {
      return localStorage.getItem("lyricz-theme") || "auto";
    } catch (e) {
      return "auto";
    }
  }

  function apply(mode) {
    if (mode === "auto") root.removeAttribute("data-theme");
    else root.setAttribute("data-theme", mode);
    if (button) {
      button.setAttribute("aria-label", button.dataset["label" + mode.charAt(0).toUpperCase() + mode.slice(1)]);
      button.querySelectorAll("svg").forEach(function (icon) {
        icon.hidden = icon.dataset.mode !== mode;
      });
    }
  }

  var mode = stored();
  apply(mode);
  if (button) {
    button.addEventListener("click", function () {
      mode = order[(order.indexOf(mode) + 1) % order.length];
      try {
        localStorage.setItem("lyricz-theme", mode);
      } catch (e) {}
      apply(mode);
    });
  }

  var reel = document.querySelector(".reel");
  if (!reel) return;
  var lines = Array.prototype.slice.call(reel.children);
  var stage = reel.parentElement;
  var index = 2;
  var still = window.matchMedia("(prefers-reduced-motion: reduce)");

  function show() {
    lines.forEach(function (line, i) {
      line.classList.toggle("now", i === index);
    });
    var target = lines[index];
    var offset = target.offsetTop + target.offsetHeight / 2 - stage.clientHeight * 0.42;
    reel.style.transform = "translateY(" + -Math.max(0, offset) + "px)";
  }

  show();
  window.addEventListener("resize", show);
  setInterval(function () {
    if (still.matches || document.hidden) return;
    index = (index + 1) % lines.length;
    show();
  }, 2600);
})();
