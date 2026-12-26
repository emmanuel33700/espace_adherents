package fr.espaceadh.adherents.service;

import fr.espaceadh.adherents.dto.AdherentDto;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;

@Service
@RequestScope
public class PhotoService {
    private static final int LIMIT = 10 * 1024 * 1024;
    private final AdherentService members;
    private final Path root;
    private Set<Long> represented;

    public PhotoService(AdherentService members, @Value("${folder.path.photo.profil:}") String folder) {
        this.members = members;
        root = folder.isBlank() ? null : Path.of(folder);
    }

    boolean visible(AdherentDto member) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (member == null || member.getId() == null || member.getId() <= 0 ||
                auth == null || !auth.isAuthenticated() || auth.getName() == null ||
                auth.getAuthorities().stream().noneMatch(a -> "SCOPE_ress-adherent-read".equals(a.getAuthority()))) {
            return false;
        }
        if (auth.getName().equalsIgnoreCase(member.getEmail()) ||
                auth.getAuthorities().stream().anyMatch(a -> Set.of("CONSEIL", "ROLE_CONSEIL").contains(a.getAuthority())) ||
                (member.isPublicContact() && member.isAdhesionSaisonCourante())) return true;

        if (represented == null) {
            represented = new HashSet<>();
            var viewer = members.recupererAdherent(auth.getName());
            if (viewer != null && viewer.getId() != null && viewer.getId() > 0) {
                for (var link : members.getLiensAdherent(viewer.getId())) {
                    if (viewer.getId().equals(link.getIdAdhRepresentant())) represented.add(link.getIdAdhRepresente());
                }
            }
        }
        return represented.contains(member.getId());
    }

    private Path resolve(String key) throws IOException {
        if (root == null || !root.isAbsolute() || !root.equals(root.toRealPath()) ||
                key.contains("/") || key.contains("\\") || key.equals(".") || key.equals("..")) {
            throw new IOException();
        }
        return root.resolve(key);
    }

    private Path existing(AdherentDto member) throws IOException {
        String key = member.getLienPhotoProfil();
        if (key == null || key.isBlank() || !visible(member)) return null;
        Path path = resolve(key);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(path)
                || Files.size(path) == 0 || Files.size(path) > LIMIT) throw new IOException();
        return path;
    }

    private void inconsistent(Long id) {
        LoggerFactory.getLogger(PhotoService.class).warn("Photo inaccessible ou invalide pour adhérent {}", id);
    }

    public boolean available(AdherentDto member) {
        try {
            return existing(member) != null;
        } catch (IOException | InvalidPathException e) {
            inconsistent(member.getId());
            return false;
        }
    }

    public byte[] read(Long id) {
        var member = members.recupererAdherent(id);
        if (member == null || !id.equals(member.getId())) return null;
        try {
            Path file = existing(member);
            if (file == null) return null;
            try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                return png(input);
            }
        } catch (IOException | IllegalArgumentException e) {
            inconsistent(id);
            return null;
        }
    }

    public static byte[] png(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(LIMIT + 1);
        if (bytes.length > LIMIT) throw new IOException();
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException();
            var reader = readers.next();
            try {
                if (!Set.of("PNG","JPEG","GIF","BMP").contains(reader.getFormatName().toUpperCase(Locale.ROOT)))
                    throw new IOException();
                reader.setInput(stream, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > 4096 || h > 4096 || (long) w*h > 8000000) throw new IOException();
                BufferedImage image = reader.read(0);
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(image, "png", output) || output.size() > LIMIT) throw new IOException();
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (RuntimeException e) {
            throw new IOException(e);
        }
    }

    public boolean save(Long id, byte[] png) throws IOException {
        String key = UUID.randomUUID() + ".png";
        Path file = resolve(key);
        Files.createFile(file, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(
                java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));
        boolean saved = false;
        try {
            Files.write(file, png, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            saved = members.updateLienPhotoAdherent(id, key);
            return saved;
        } finally {
            if (!saved) Files.deleteIfExists(file);
        }
    }
}
