/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments

import api.controllers.validators.RulesValidator
import api.controllers.validators.resolvers.*
import api.models.errors.*
import cats.data.Validated
import cats.implicits.toFoldableOps
import v1.createAmendCodingOutUnderpayments.model.request.*

object CreateAmendCodingOutUnderpaymentsRulesValidator extends RulesValidator[CreateAmendCodingOutUnderpaymentsRequestData] {

  override def validateBusinessRules(
      parsed: CreateAmendCodingOutUnderpaymentsRequestData): Validated[Seq[MtdError], CreateAmendCodingOutUnderpaymentsRequestData] = {
    import parsed.body.taxCodeComponents.*

    combine(
      validateComponents(selfAssessmentUnderpayment, "selfAssessmentUnderpayment"),
      validateComponents(payeUnderpayment, "payeUnderpayment"),
      validateComponents(debt, "debt"),
      inYearAdjustment.fold(valid)(validateComponent(_, "/taxCodeComponents/inYearAdjustment"))
    ).onSuccess(parsed)
  }

  private def validateComponents(components: Option[Seq[TaxCodeComponent]], fieldName: String): Validated[Seq[MtdError], Unit] =
    components.getOrElse(Nil).zipWithIndex.traverse_ { (component, index) =>
      validateComponent(component, s"/taxCodeComponents/$fieldName/$index")
    }

  private def validateComponent(component: TaxCodeComponent, path: String): Validated[Seq[MtdError], Unit] =
    combine(
      ResolveParsedNumber()(component.amount, s"$path/amount"),
      validateRelatedTaxYear(component.relatedTaxYear, s"$path/relatedTaxYear")
    )

  private def validateRelatedTaxYear(relatedTaxYear: Option[String], path: String): Validated[Seq[MtdError], Unit] =
    ResolveTaxYear
      .resolverWithCustomErrors(TaxYearFormatError.withPath(path), RuleTaxYearRangeInvalidError.withPath(path))
      .resolveOptionally(relatedTaxYear)
      .toUnit

}
