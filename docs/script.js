(() => {
  const screenshots = [
    {
      src: "assets/home-full.jpg",
      title: "Home Screen",
      desc: "Kid profile switcher, animated mascot banner, categories & Continue Watching shelf."
    },
    {
      src: "assets/browse.jpg",
      title: "Kids Browse",
      desc: "11 trusted kids channels with category pills, search, Play & Save buttons."
    },
    {
      src: "assets/my-videos.jpg",
      title: "My Videos",
      desc: "Curated video library with All / Favorites toggle, search & category chips."
    },
    {
      src: "assets/downloads.jpg",
      title: "Offline Downloads",
      desc: "Private on-device storage, local video import & authorized HTTPS links."
    },
    {
      src: "assets/pin-gate.jpg",
      title: "Grown-Ups Only PIN Gate",
      desc: "4-digit keypad protecting settings, downloads, and deletions."
    },
    {
      src: "assets/parent-dashboard.jpg",
      title: "Profiles & Screen Time",
      desc: "Kid profiles, Light / OLED Dark theme switcher, daily limits & 7-day watch chart."
    },
    {
      src: "assets/safety-bedtime.jpg",
      title: "Bedtime & Safety",
      desc: "Bedtime schedule, Auto-Play, Wi-Fi-only downloads, External Links lock & Screen Pinning."
    },
    {
      src: "assets/widget-playlists.jpg",
      title: "Widget, Playlists & Categories",
      desc: "Snapping Home widget mode, custom playlists & color-coded categories."
    }
  ];

  // Theme toggle (Light / OLED Dark)
  const root = document.documentElement;
  const themeToggle = document.getElementById("themeToggle");
  const savedTheme = localStorage.getItem("kiddoflix_site_theme");
  if (savedTheme === "dark" || savedTheme === "light") {
    root.setAttribute("data-theme", savedTheme);
  }
  themeToggle?.addEventListener("click", () => {
    const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
    root.setAttribute("data-theme", next);
    localStorage.setItem("kiddoflix_site_theme", next);
    themeToggle.setAttribute(
      "aria-label",
      next === "dark" ? "Switch to light theme" : "Switch to dark theme"
    );
  });

  // Mobile menu
  const mobileMenuBtn = document.getElementById("mobileMenuBtn");
  const navLinks = document.getElementById("navLinks");
  mobileMenuBtn?.addEventListener("click", () => {
    const isOpen = navLinks.classList.toggle("is-open");
    mobileMenuBtn.setAttribute("aria-expanded", String(isOpen));
  });
  navLinks?.querySelectorAll("a").forEach((link) => {
    link.addEventListener("click", () => {
      navLinks.classList.remove("is-open");
      mobileMenuBtn?.setAttribute("aria-expanded", "false");
    });
  });

  // Screenshot filter pills
  const filterPills = document.querySelectorAll(".filter-pill");
  const shotCards = document.querySelectorAll(".shot-card");
  const track = document.getElementById("shotsTrack");

  filterPills.forEach((pill) => {
    pill.addEventListener("click", () => {
      const target = pill.dataset.filter;
      filterPills.forEach((p) => {
        p.classList.toggle("active", p === pill);
        p.setAttribute("aria-selected", String(p === pill));
      });
      shotCards.forEach((card) => {
        const match = target === "all" || card.dataset.group === target;
        card.classList.toggle("is-hidden", !match);
      });
      track?.scrollTo({ left: 0, behavior: "smooth" });
    });
  });

  // Carousel prev/next buttons
  const stepWidth = 286;
  document.getElementById("carouselPrev")?.addEventListener("click", () => {
    track?.scrollBy({ left: -stepWidth, behavior: "smooth" });
  });
  document.getElementById("carouselNext")?.addEventListener("click", () => {
    track?.scrollBy({ left: stepWidth, behavior: "smooth" });
  });

  // Full-size Lightbox viewer
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightboxImg");
  const lightboxTitle = document.getElementById("lightboxTitle");
  const lightboxDesc = document.getElementById("lightboxDesc");
  const lightboxScroll = lightbox?.querySelector(".lightbox-scroll");
  let activeIndex = 0;

  function showSlide(index) {
    activeIndex = (index + screenshots.length) % screenshots.length;
    const item = screenshots[activeIndex];
    if (lightboxImg) {
      lightboxImg.src = item.src;
      lightboxImg.alt = `${item.title} — ${item.desc}`;
    }
    if (lightboxTitle) lightboxTitle.textContent = item.title;
    if (lightboxDesc) lightboxDesc.textContent = item.desc;
    if (lightboxScroll) lightboxScroll.scrollTop = 0;
  }

  function openLightbox(index) {
    showSlide(index);
    if (!lightbox) return;
    lightbox.hidden = false;
    document.body.style.overflow = "hidden";
    document.getElementById("lightboxClose")?.focus();
  }

  function closeLightbox() {
    if (!lightbox || lightbox.hidden) return;
    lightbox.hidden = true;
    document.body.style.overflow = "";
  }

  document.querySelectorAll("[data-lightbox-index]").forEach((btn) => {
    btn.addEventListener("click", () => {
      openLightbox(Number(btn.dataset.lightboxIndex) || 0);
    });
  });

  document.getElementById("lightboxClose")?.addEventListener("click", closeLightbox);
  document.getElementById("lightboxBackdrop")?.addEventListener("click", closeLightbox);
  document.getElementById("lightboxPrev")?.addEventListener("click", () => showSlide(activeIndex - 1));
  document.getElementById("lightboxNext")?.addEventListener("click", () => showSlide(activeIndex + 1));

  document.addEventListener("keydown", (e) => {
    if (!lightbox || lightbox.hidden) return;
    if (e.key === "Escape") closeLightbox();
    if (e.key === "ArrowLeft") showSlide(activeIndex - 1);
    if (e.key === "ArrowRight") showSlide(activeIndex + 1);
  });

  // Scroll reveal
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-visible"));
  }
})();
