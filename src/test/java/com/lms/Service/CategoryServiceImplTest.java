package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.CategoryMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Model.Entity.Category;
import com.lms.Service.impl.CategoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CategoryService 全面测试
 * 覆盖：分类添加、更新、删除、获取全部分类（树形结构）
 */
@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private BookMapper bookMapper;

    @InjectMocks
    private CategoryServiceImpl categoryService;

    // ==================== getAllCategories 测试 ====================

    @Test
    void getAllCategories_flatList_returnsRootCategories() {
        List<Category> flat = List.of(
                Category.builder().categoryId(1L).categoryName("文学").parentId(0L).build(),
                Category.builder().categoryId(2L).categoryName("科技").parentId(0L).build(),
                Category.builder().categoryId(3L).categoryName("历史").parentId(0L).build()
        );
        when(categoryMapper.selectCategoryAll()).thenReturn(flat);

        List<Category> result = categoryService.getAllCategories();

        assertEquals(3, result.size());
    }

    @Test
    void getAllCategories_treeStructure_buildsChildren() {
        List<Category> flat = List.of(
                Category.builder().categoryId(1L).categoryName("文学").parentId(0L).build(),
                Category.builder().categoryId(2L).categoryName("小说").parentId(1L).build(),
                Category.builder().categoryId(3L).categoryName("散文").parentId(1L).build(),
                Category.builder().categoryId(4L).categoryName("科幻").parentId(0L).build()
        );
        when(categoryMapper.selectCategoryAll()).thenReturn(flat);

        List<Category> result = categoryService.getAllCategories();

        // 应该返回4个根节点（实际是带子节点的树）
        // "文学"有2个子节点
        Category literature = result.stream()
                .filter(c -> c.getCategoryId().equals(1L))
                .findFirst().orElse(null);
        assertNotNull(literature);
        assertEquals(2, literature.getChildren().size());
    }

    @Test
    void getAllCategories_empty_returnsEmptyList() {
        when(categoryMapper.selectCategoryAll()).thenReturn(List.of());
        List<Category> result = categoryService.getAllCategories();
        assertTrue(result.isEmpty());
    }

    @Test
    void getAllCategories_nullParentId_treatedAsRoot() {
        List<Category> flat = List.of(
                Category.builder().categoryId(1L).categoryName("文学").parentId(null).build(),
                Category.builder().categoryId(2L).categoryName("科技").parentId(0L).build()
        );
        when(categoryMapper.selectCategoryAll()).thenReturn(flat);

        List<Category> result = categoryService.getAllCategories();
        assertEquals(2, result.size());
    }

    @Test
    void getAllCategories_orphanedChild_becomesRoot() {
        // 子分类的父ID指向不存在的分类
        List<Category> flat = List.of(
                Category.builder().categoryId(1L).categoryName("文学").parentId(0L).build(),
                Category.builder().categoryId(2L).categoryName("孤立分类").parentId(999L).build()
        );
        when(categoryMapper.selectCategoryAll()).thenReturn(flat);

        List<Category> result = categoryService.getAllCategories();
        assertEquals(2, result.size()); // 两个都成为根节点
    }

    // ==================== addCategory 测试 ====================

    @Test
    void addCategory_topLevel_setsLevel1() {
        Category newCat = Category.builder()
                .categoryName("新分类")
                .parentId(0L)
                .build();

        when(categoryMapper.selectCategoryAll()).thenReturn(List.of());
        doAnswer(inv -> null).when(categoryMapper).insertCategory(any(Category.class));

        categoryService.addCategory(newCat);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).insertCategory(captor.capture());
        assertEquals(1, captor.getValue().getLevel());
    }

    @Test
    void addCategory_withParent_setsCorrectLevelAndPath() {
        Category parent = Category.builder()
                .categoryId(1L).categoryName("文学").level(1).path("1")
                .build();
        Category newCat = Category.builder()
                .categoryName("小说").parentId(1L)
                .build();

        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(parent));
        when(categoryMapper.selectCategoryById(1L)).thenReturn(parent);
        doAnswer(inv -> null).when(categoryMapper).insertCategory(any(Category.class));

        categoryService.addCategory(newCat);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).insertCategory(captor.capture());
        assertEquals(2, captor.getValue().getLevel());
        assertNotNull(captor.getValue().getPath());
    }

    @Test
    void addCategory_duplicateNameInSameParent_throwsException() {
        Category existing = Category.builder()
                .categoryId(1L).categoryName("文学").parentId(0L)
                .build();
        Category newCat = Category.builder()
                .categoryName("文学").parentId(0L)
                .build();

        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(existing));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.addCategory(newCat));
        assertEquals("同一父分类下不能有重名的子分类", ex.getMessage());
    }

    @Test
    void addCategory_sameNameDifferentParent_succeeds() {
        Category existing = Category.builder()
                .categoryId(1L).categoryName("文学").parentId(0L)
                .build();
        Category newCat = Category.builder()
                .categoryName("文学").parentId(2L) // 不同父分类
                .build();

        Category parent2 = Category.builder()
                .categoryId(2L).categoryName("分类2").parentId(0L).level(1)
                .build();

        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(existing, parent2));
        when(categoryMapper.selectCategoryById(2L)).thenReturn(parent2);
        doAnswer(inv -> null).when(categoryMapper).insertCategory(any(Category.class));

        assertDoesNotThrow(() -> categoryService.addCategory(newCat));
    }

    @Test
    void addCategory_emptyName_throwsException() {
        Category newCat = Category.builder().categoryName("").build();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.addCategory(newCat));
        assertEquals("分类名称不能为空", ex.getMessage());
    }

    @Test
    void addCategory_nullParentId_invalidParent_throwsException() {
        Category newCat = Category.builder()
                .categoryName("子分类").parentId(999L)
                .build();

        when(categoryMapper.selectCategoryAll()).thenReturn(List.of());
        when(categoryMapper.selectCategoryById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.addCategory(newCat));
        assertEquals("父分类不存在", ex.getMessage());
    }

    // ==================== updateCategory 测试 ====================

    @Test
    void updateCategory_success_updatesName() {
        Category existing = Category.builder()
                .categoryId(5L).categoryName("旧名称").parentId(0L).level(1)
                .build();
        Category update = Category.builder()
                .categoryId(5L).categoryName("新名称").parentId(0L)
                .build();

        when(categoryMapper.selectCategoryById(5L)).thenReturn(existing);

        categoryService.updateCategory(update);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).updateCategory(captor.capture());
        assertEquals("新名称", captor.getValue().getCategoryName());
    }

    @Test
    void updateCategory_notExists_throwsException() {
        when(categoryMapper.selectCategoryById(999L)).thenReturn(null);

        Category update = Category.builder().categoryId(999L).categoryName("Name").build();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.updateCategory(update));
        assertEquals("分类不存在", ex.getMessage());
    }

    @Test
    void updateCategory_moveToOwnDescendant_throwsException() {
        Category parent = Category.builder()
                .categoryId(1L).categoryName("文学").parentId(0L).level(1).path("1")
                .build();
        Category child = Category.builder()
                .categoryId(2L).categoryName("小说").parentId(1L).level(2).path("1/2")
                .build();

        Category update = Category.builder()
                .categoryId(1L).categoryName("文学").parentId(2L) // 移动到自己的子分类下
                .build();

        when(categoryMapper.selectCategoryById(1L)).thenReturn(parent);
        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(parent, child));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.updateCategory(update));
        assertEquals("不能将分类移动到自己的子分类下", ex.getMessage());
    }

    @Test
    void updateCategory_moveToRoot_updatesLevelAndPath() {
        Category parent = Category.builder()
                .categoryId(1L).categoryName("文学").parentId(0L).level(1).path("1")
                .build();
        Category child = Category.builder()
                .categoryId(2L).categoryName("小说").parentId(1L).level(2).path("1/2")
                .build();

        Category update = Category.builder()
                .categoryId(2L).categoryName("小说").parentId(0L) // 移动到根
                .build();

        when(categoryMapper.selectCategoryById(2L)).thenReturn(child);
        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(parent, child));

        categoryService.updateCategory(update);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).updateCategory(captor.capture());
        assertEquals(1, captor.getValue().getLevel());
    }

    // ==================== deleteCategory 测试 ====================

    @Test
    void deleteCategory_success_deletesAndPromotesChildren() {
        Category parent = Category.builder()
                .categoryId(2L).categoryName("文学").parentId(0L).level(1)
                .build();
        Category child = Category.builder()
                .categoryId(3L).categoryName("小说").parentId(2L).level(2).path("2/3")
                .build();

        when(categoryMapper.selectCategoryById(2L)).thenReturn(parent);
        when(categoryMapper.selectCategoryAll()).thenReturn(List.of(parent, child));

        categoryService.deleteCategory(2L);

        verify(categoryMapper).deleteCategoryById(2L);
        // 子分类应该上移到根级别
        ArgumentCaptor<Category> childCaptor = ArgumentCaptor.forClass(Category.class);
        verify(categoryMapper).updateCategory(childCaptor.capture());
        assertEquals(1, childCaptor.getValue().getLevel());
    }

    @Test
    void deleteCategory_systemDefault_throwsException() {
        when(categoryMapper.selectCategoryById(1L)).thenReturn(
                Category.builder().categoryId(1L).categoryName("未分类").build());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.deleteCategory(1L));
        assertEquals("不能删除系统预设的\"未分类\"分类", ex.getMessage());
    }

    @Test
    void deleteCategory_notExists_throwsException() {
        when(categoryMapper.selectCategoryById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> categoryService.deleteCategory(999L));
        assertEquals("分类不存在", ex.getMessage());
    }
}
