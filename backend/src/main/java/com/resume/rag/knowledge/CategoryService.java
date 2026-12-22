package com.resume.rag.knowledge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);

    private final CategoryStore categoryStore;

    public CategoryService(CategoryStore categoryStore) {
        this.categoryStore = categoryStore;
    }

    public List<CategoryResponse> list() {
        return categoryStore.findAllWithCount();
    }

    public CategoryResponse create(CategoryRequest request) {
        String name = normalizeName(request.name());
        if (categoryStore.existsByNameIgnoreCase(name, null)) {
            throw new IllegalArgumentException("已存在同名分类，请使用其他名称。");
        }
        CategoryResponse created = categoryStore.create(name);
        log.info("Category created: id={}, name={}", created.id(), created.name());
        return created;
    }

    public CategoryResponse update(String id, CategoryRequest request) {
        String name = normalizeName(request.name());
        if (categoryStore.findById(id).isEmpty()) {
            throw new IllegalArgumentException("分类不存在，无法修改。");
        }
        if (categoryStore.existsByNameIgnoreCase(name, id)) {
            throw new IllegalArgumentException("已存在同名分类，请使用其他名称。");
        }
        CategoryResponse updated = categoryStore.update(id, name);
        log.info("Category updated: id={}, name={}", updated.id(), updated.name());
        return updated;
    }

    public void delete(String id) {
        if (!categoryStore.deleteById(id)) {
            throw new IllegalArgumentException("分类不存在，无法删除。");
        }
        log.info("Category deleted: id={}", id);
    }

    private static String normalizeName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("分类名称不能为空。");
        }
        return name;
    }
}
