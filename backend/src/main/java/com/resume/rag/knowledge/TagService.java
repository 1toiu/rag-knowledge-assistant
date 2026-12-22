package com.resume.rag.knowledge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TagService {

    private static final Logger log = LoggerFactory.getLogger(TagService.class);

    private final TagStore tagStore;

    public TagService(TagStore tagStore) {
        this.tagStore = tagStore;
    }

    public List<TagResponse> list() {
        return tagStore.findAllWithCount();
    }

    public TagResponse create(TagRequest request) {
        String name = normalizeName(request.name());
        if (tagStore.existsByNameIgnoreCase(name, null)) {
            throw new IllegalArgumentException("已存在同名标签，请使用其他名称。");
        }
        TagResponse created = tagStore.create(name);
        log.info("Tag created: id={}, name={}", created.id(), created.name());
        return created;
    }

    public TagResponse update(String id, TagRequest request) {
        String name = normalizeName(request.name());
        if (tagStore.findById(id).isEmpty()) {
            throw new IllegalArgumentException("标签不存在，无法修改。");
        }
        if (tagStore.existsByNameIgnoreCase(name, id)) {
            throw new IllegalArgumentException("已存在同名标签，请使用其他名称。");
        }
        TagResponse updated = tagStore.update(id, name);
        log.info("Tag updated: id={}, name={}", updated.id(), updated.name());
        return updated;
    }

    public void delete(String id) {
        if (!tagStore.deleteById(id)) {
            throw new IllegalArgumentException("标签不存在，无法删除。");
        }
        log.info("Tag deleted: id={}", id);
    }

    private static String normalizeName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("标签名称不能为空。");
        }
        return name;
    }
}
