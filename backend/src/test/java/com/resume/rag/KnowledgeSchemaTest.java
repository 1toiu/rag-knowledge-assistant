package com.resume.rag;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class KnowledgeSchemaTest {
    @Autowired JdbcTemplate db;

    @Test
    void keepsKnowledgeWhenAuthorCategoryAndTagsAreRemoved() {
        db.update("INSERT INTO users(id,username,password_hash) VALUES ('u','demo','stub')");
        db.update("INSERT INTO roles(id,code,name) VALUES ('r','TEST_ROLE','测试角色')");
        db.update("INSERT INTO user_roles(user_id,role_id) VALUES ('u','r')");
        db.update("INSERT INTO categories(id,name) VALUES ('c','课程')");
        db.update("INSERT INTO tags(id,name) VALUES ('t','考试')");
        db.update("""
                INSERT INTO knowledge_entries(id,title,content,author_id,category_id)
                VALUES ('e','考试安排','周五上午','u','c')
                """);
        db.update("INSERT INTO knowledge_entry_tags(entry_id,tag_id) VALUES ('e','t')");
        db.update("DELETE FROM users WHERE id='u'");
        db.update("DELETE FROM categories WHERE id='c'");
        db.update("DELETE FROM tags WHERE id='t'");
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM user_roles WHERE user_id='u'", Integer.class));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM knowledge_entry_tags WHERE entry_id='e'", Integer.class));
        assertEquals("周五上午", db.queryForObject("""
                SELECT content FROM knowledge_entries
                WHERE id='e' AND author_id IS NULL AND category_id IS NULL
                """, String.class));
    }

    @Test
    void rejectsMissingRoleAndUser() {
        assertThrows(DataIntegrityViolationException.class, () ->
                db.update("INSERT INTO user_roles(user_id,role_id) VALUES ('missing','missing')"));
    }
}
