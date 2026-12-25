const choices = document.querySelectorAll("#features button");
const preview = document.querySelector("#features .preview img");

for (const choice of choices) {
  choice.addEventListener("click", () => {
    for (const button of choices) {
      button.setAttribute("aria-pressed", String(button === choice));
    }
    preview.alt = choice.firstChild.textContent.trim() + " screen";
    preview.src = choice.dataset.screen;
  });
}

const motion = window.matchMedia("(prefers-reduced-motion: no-preference)");

preview.addEventListener("load", () => {
  if (motion.matches) {
    preview.animate(
      [{ opacity: 0.5, transform: "translateY(8px)" }, { opacity: 1, transform: "none" }],
      { duration: 260, easing: "ease-out" }
    );
  }
});

if (motion.matches && "IntersectionObserver" in window) {
  const observer = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (entry.isIntersecting) {
        entry.target.classList.add("arrived");
        observer.unobserve(entry.target);
      }
    }
  }, { threshold: 0.1 });

  const entrances = [
    ".benefits > div",
    ".tour h2",
    ".tour button",
    ".preview",
    ".difference h2",
    ".difference > p",
    ".reasons article",
    "#faq h2",
    "#faq details",
    "footer",
  ];
  document.querySelectorAll(entrances.join(",")).forEach((item) => observer.observe(item));
}
