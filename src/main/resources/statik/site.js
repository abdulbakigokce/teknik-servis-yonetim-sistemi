// Silme gibi geri alınamayan işlemlerden önce onay ister
document.addEventListener("submit", (e) => {
    const soru = e.target.dataset.onay;
    if (soru && !confirm(soru)) e.preventDefault();
});
