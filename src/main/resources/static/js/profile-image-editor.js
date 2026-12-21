window.ProfileImageEditor = (() => {

    async function resize(file, text) {

        const maxSize = 512;
        const maxBytes = 512 * 1024;

        const objectUrl = URL.createObjectURL(file);

        try {

            const image = await new Promise((resolve, reject) => {

                const img = new Image();

                img.onload = () => resolve(img);

                img.onerror = () => reject(
                    new Error(text.imageProcessError)
                );

                img.src = objectUrl;

            });

            const cropSize = Math.min(
                image.naturalWidth,
                image.naturalHeight
            );

            const targetSize = Math.min(
                maxSize,
                cropSize
            );

            const canvas = document.createElement('canvas');

            canvas.width = targetSize;
            canvas.height = targetSize;

            const context = canvas.getContext('2d');

            if (!context) {
                throw new Error(text.imageProcessError);
            }

            context.fillStyle = '#ffffff';

            context.fillRect(
                0,
                0,
                targetSize,
                targetSize
            );

            context.drawImage(
                image,
                (image.naturalWidth - cropSize) / 2,
                (image.naturalHeight - cropSize) / 2,
                cropSize,
                cropSize,
                0,
                0,
                targetSize,
                targetSize
            );

            for (const quality of [0.9, 0.75, 0.6]) {

                const blob = await new Promise(resolve => {

                    canvas.toBlob(
                        resolve,
                        'image/jpeg',
                        quality
                    );

                });

                if (blob && blob.size <= maxBytes) {
                    return blob;
                }

            }

            throw new Error(text.imageSizeError);

        } finally {

            URL.revokeObjectURL(objectUrl);

        }
    }

    return { resize };

})();
