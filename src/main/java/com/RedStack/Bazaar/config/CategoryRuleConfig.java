package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.rules.CategoryRule;
import com.RedStack.Bazaar.rules.ClothesRule;
import com.RedStack.Bazaar.rules.ElectronicsRule;
import com.RedStack.Bazaar.rules.FurnitureRule;
import com.RedStack.Bazaar.rules.ToysRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.EnumMap;
import java.util.Map;

@Configuration
public class CategoryRuleConfig {

    @Bean
    public Map<Category, CategoryRule> categoryRules(
            ClothesRule clothesRule,
            ElectronicsRule electronicsRule,
            FurnitureRule furnitureRule,
            ToysRule toysRule
    ) {
        Map<Category, CategoryRule> rules = new EnumMap<>(Category.class);
        rules.put(Category.CLOTHES, clothesRule);
        rules.put(Category.ELECTRONICS, electronicsRule);
        rules.put(Category.FURNITURE, furnitureRule);
        rules.put(Category.TOYS, toysRule);
        return rules;
    }
}